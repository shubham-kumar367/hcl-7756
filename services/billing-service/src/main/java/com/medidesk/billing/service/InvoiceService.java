package com.medidesk.billing.service;

import com.medidesk.billing.client.AuthLookupGateway;
import com.medidesk.billing.dto.request.ApplyDiscountRequest;
import com.medidesk.billing.dto.request.RecordPaymentRequest;
import com.medidesk.billing.dto.response.InvoicePdfFile;
import com.medidesk.billing.dto.response.InvoiceResponse;
import com.medidesk.billing.dto.response.PaymentResponse;
import com.medidesk.billing.entity.Invoice;
import com.medidesk.billing.entity.Payment;
import com.medidesk.billing.enums.InvoiceStatus;
import com.medidesk.billing.exception.BusinessValidationException;
import com.medidesk.billing.exception.ConflictException;
import com.medidesk.billing.exception.ResourceNotFoundException;
import com.medidesk.billing.exception.TooManyRequestsException;
import com.medidesk.billing.messaging.InvoiceCreatedDomainEvent;
import com.medidesk.billing.messaging.InvoicePaidDomainEvent;
import com.medidesk.billing.repository.InvoiceRepository;
import com.medidesk.billing.repository.PaymentRepository;
import com.medidesk.billing.security.AuthenticatedUser;
import com.medidesk.common.enums.Role;
import com.medidesk.common.event.InvoiceCreatedEvent;
import com.medidesk.common.event.InvoicePaidEvent;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class InvoiceService {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final InvoiceRepository invoiceRepository;
    private final PaymentRepository paymentRepository;
    private final InvoiceCreationService invoiceCreationService;
    private final InvoicePdfService invoicePdfService;
    private final AuthLookupGateway authLookupGateway;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;
    private final BigDecimal receptionistMaxDiscountPercent;
    private final long resendCooldownSeconds;
    private final Map<Long, Instant> lastResendByInvoice = new ConcurrentHashMap<>();

    public InvoiceService(InvoiceRepository invoiceRepository,
                          PaymentRepository paymentRepository,
                          InvoiceCreationService invoiceCreationService,
                          InvoicePdfService invoicePdfService,
                          AuthLookupGateway authLookupGateway,
                          ApplicationEventPublisher eventPublisher,
                          Clock clock,
                          @Value("${medidesk.billing.receptionist-max-discount-percent:20.0}") BigDecimal receptionistMaxDiscountPercent) {
        this(invoiceRepository, paymentRepository, invoiceCreationService, invoicePdfService,
                authLookupGateway, eventPublisher, clock, receptionistMaxDiscountPercent, 30L);
    }

    @Autowired
    public InvoiceService(InvoiceRepository invoiceRepository,
                          PaymentRepository paymentRepository,
                          InvoiceCreationService invoiceCreationService,
                          InvoicePdfService invoicePdfService,
                          AuthLookupGateway authLookupGateway,
                          ApplicationEventPublisher eventPublisher,
                          Clock clock,
                          @Value("${medidesk.billing.receptionist-max-discount-percent:20.0}") BigDecimal receptionistMaxDiscountPercent,
                          @Value("${medidesk.billing.resend-cooldown-seconds:30}") long resendCooldownSeconds) {
        this.invoiceRepository = invoiceRepository;
        this.paymentRepository = paymentRepository;
        this.invoiceCreationService = invoiceCreationService;
        this.invoicePdfService = invoicePdfService;
        this.authLookupGateway = authLookupGateway;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
        this.receptionistMaxDiscountPercent = receptionistMaxDiscountPercent;
        this.resendCooldownSeconds = resendCooldownSeconds;
    }

    @Transactional(readOnly = true)
    public Page<InvoiceResponse> listInvoices(InvoiceStatus status,
                                              Pageable pageable,
                                              AuthenticatedUser actor) {
        Long patientId = null;
        Long doctorId = null;

        if (actor.role() == Role.PATIENT) {
            patientId = authLookupGateway.getPatientByUserId(actor.userId()).id();
        } else if (actor.role() == Role.DOCTOR) {
            doctorId = authLookupGateway.getDoctorByUserId(actor.userId()).id();
        }

        return invoiceRepository.searchInvoices(status, patientId, doctorId, pageable)
                .map(inv -> toResponse(inv, List.of()));
    }

    @Transactional(readOnly = true)
    public InvoiceResponse getInvoice(Long id, AuthenticatedUser actor) {
        Invoice invoice = findInvoiceOrThrow(id);
        enforceReadAccess(invoice, actor);
        List<PaymentResponse> payments = paymentRepository.findByInvoiceIdOrderByPaidAtAscIdAsc(id)
                .stream()
                .map(this::toPaymentResponse)
                .toList();
        return toResponse(invoice, payments);
    }

    @Transactional(readOnly = true)
    public InvoicePdfFile generateInvoicePdf(Long id, AuthenticatedUser actor) {
        Invoice invoice = findInvoiceOrThrow(id);
        enforceReadAccess(invoice, actor);
        List<Payment> payments = paymentRepository.findByInvoiceIdOrderByPaidAtAscIdAsc(id);
        return new InvoicePdfFile(invoice.getInvoiceNo(), invoicePdfService.generatePdf(invoice, payments));
    }

    @Transactional(readOnly = true)
    public InvoicePdfFile generateInvoicePdfInternal(Long id) {
        Invoice invoice = findInvoiceOrThrow(id);
        List<Payment> payments = paymentRepository.findByInvoiceIdOrderByPaidAtAscIdAsc(id);
        return new InvoicePdfFile(invoice.getInvoiceNo(), invoicePdfService.generatePdf(invoice, payments));
    }

    @Transactional
    public void resendInvoiceEmail(Long id, AuthenticatedUser actor) {
        if (actor.role() != Role.RECEPTIONIST && actor.role() != Role.ADMIN) {
            throw new AccessDeniedException("Only receptionists or admins can resend invoice emails");
        }

        Invoice invoice = findInvoiceOrThrow(id);
        if (invoice.getStatus() != InvoiceStatus.PENDING && invoice.getStatus() != InvoiceStatus.PAID) {
            throw new ConflictException("Only PENDING or PAID invoices can be emailed");
        }

        Instant now = clock.instant();
        lastResendByInvoice.compute(id, (key, previous) -> {
            if (previous != null && resendCooldownSeconds > 0
                    && now.isBefore(previous.plusSeconds(resendCooldownSeconds))) {
                throw new TooManyRequestsException(
                        "Please wait at least " + resendCooldownSeconds + " seconds before resending this invoice email");
            }
            return now;
        });

        String eventId = UUID.randomUUID().toString();
        LocalDateTime occurredAt = LocalDateTime.now(clock);
        if (invoice.getStatus() == InvoiceStatus.PAID) {
            eventPublisher.publishEvent(new InvoicePaidDomainEvent(new InvoicePaidEvent(
                    eventId,
                    occurredAt,
                    invoice.getId(),
                    invoice.getInvoiceNo(),
                    invoice.getAppointmentId(),
                    invoice.getPatientId(),
                    invoice.getDoctorId(),
                    invoice.getTotalAmount(),
                    true
            )));
        } else {
            eventPublisher.publishEvent(new InvoiceCreatedDomainEvent(new InvoiceCreatedEvent(
                    eventId,
                    occurredAt,
                    invoice.getId(),
                    invoice.getInvoiceNo(),
                    invoice.getAppointmentId(),
                    invoice.getPatientId(),
                    invoice.getDoctorId(),
                    invoice.getTotalAmount(),
                    invoice.getPatientName(),
                    true
            )));
        }
    }

    @Transactional
    public InvoiceResponse applyDiscount(Long id, ApplyDiscountRequest request, AuthenticatedUser actor) {
        if (actor.role() != Role.RECEPTIONIST && actor.role() != Role.ADMIN) {
            throw new AccessDeniedException("Only receptionists or admins can apply discounts");
        }

        Invoice invoice = findInvoiceOrThrow(id);
        if (invoice.getStatus() != InvoiceStatus.PENDING) {
            throw new ConflictException("Discounts can only be applied to PENDING invoices");
        }

        BigDecimal fee = invoice.getConsultationFee().setScale(2, RoundingMode.HALF_UP);
        BigDecimal discount = request.discountAmount().setScale(2, RoundingMode.HALF_UP);

        if (discount.compareTo(BigDecimal.ZERO) < 0 || discount.compareTo(fee) > 0) {
            throw new BusinessValidationException("Discount must be between 0.00 and consultation fee " + fee);
        }

        BigDecimal receptionistCap = fee.multiply(receptionistMaxDiscountPercent)
                .divide(HUNDRED, 2, RoundingMode.HALF_UP);
        if (actor.role() == Role.RECEPTIONIST && discount.compareTo(receptionistCap) > 0) {
            throw new AccessDeniedException(
                    "Receptionist discount cannot exceed " + receptionistMaxDiscountPercent
                            + "% (" + receptionistCap + "); admin approval required");
        }

        if (actor.role() == Role.ADMIN) {
            invoice.setDiscountApprovedBy(actor.userId());
        } else {
            invoice.setDiscountApprovedBy(null);
        }

        BigDecimal tax = invoiceCreationService.calculateTax(fee, discount);
        BigDecimal total = fee.subtract(discount).add(tax).setScale(2, RoundingMode.HALF_UP);

        invoice.setDiscountAmount(discount);
        invoice.setTaxAmount(tax);
        invoice.setTotalAmount(total);

        Invoice saved = invoiceRepository.saveAndFlush(invoice);
        List<PaymentResponse> payments = paymentRepository.findByInvoiceIdOrderByPaidAtAscIdAsc(id)
                .stream().map(this::toPaymentResponse).toList();
        return toResponse(saved, payments);
    }

    @Transactional
    public InvoiceResponse recordPayment(Long id, RecordPaymentRequest request, AuthenticatedUser actor) {
        if (actor.role() != Role.RECEPTIONIST && actor.role() != Role.ADMIN) {
            throw new AccessDeniedException("Only receptionists or admins can record payments");
        }

        Invoice invoice = findInvoiceOrThrow(id);
        if (invoice.getStatus() == InvoiceStatus.PAID) {
            throw new ConflictException("Invoice is already paid; duplicate payment rejected");
        }
        if (invoice.getStatus() != InvoiceStatus.PENDING) {
            throw new ConflictException("Payment can only be recorded for PENDING invoices");
        }

        BigDecimal amount = request.amount().setScale(2, RoundingMode.HALF_UP);
        BigDecimal expected = invoice.getTotalAmount().setScale(2, RoundingMode.HALF_UP);
        if (amount.compareTo(expected) != 0) {
            throw new BusinessValidationException(
                    "Partial or over-payments are not allowed; payment must equal invoice total " + expected);
        }

        Payment payment = new Payment();
        payment.setInvoice(invoice);
        payment.setAmount(amount);
        payment.setMethod(request.method());
        payment.setTransactionRef(trimToNull(request.transactionRef()));
        payment.setReceivedBy(actor.userId());
        paymentRepository.save(payment);

        invoice.setStatus(InvoiceStatus.PAID);
        Invoice saved = invoiceRepository.saveAndFlush(invoice);

        eventPublisher.publishEvent(new InvoicePaidDomainEvent(new InvoicePaidEvent(
                UUID.randomUUID().toString(),
                LocalDateTime.now(clock),
                saved.getId(),
                saved.getInvoiceNo(),
                saved.getAppointmentId(),
                saved.getPatientId(),
                saved.getDoctorId(),
                amount
        )));

        List<PaymentResponse> payments = paymentRepository.findByInvoiceIdOrderByPaidAtAscIdAsc(id)
                .stream().map(this::toPaymentResponse).toList();
        return toResponse(saved, payments);
    }

    private void enforceReadAccess(Invoice invoice, AuthenticatedUser actor) {
        if (actor.role() == Role.PATIENT) {
            Long patientId = authLookupGateway.getPatientByUserId(actor.userId()).id();
            if (!invoice.getPatientId().equals(patientId)) {
                throw new AccessDeniedException("Patients can only view their own invoices");
            }
        } else if (actor.role() == Role.DOCTOR) {
            Long doctorId = authLookupGateway.getDoctorByUserId(actor.userId()).id();
            if (!invoice.getDoctorId().equals(doctorId)) {
                throw new AccessDeniedException("Doctors can only view invoices for their own visits");
            }
        }
    }

    private Invoice findInvoiceOrThrow(Long id) {
        return invoiceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found with id: " + id));
    }

    private InvoiceResponse toResponse(Invoice inv, List<PaymentResponse> payments) {
        return new InvoiceResponse(
                inv.getId(),
                inv.getInvoiceNo(),
                inv.getAppointmentId(),
                inv.getPatientId(),
                inv.getDoctorId(),
                inv.getPatientName(),
                inv.getDoctorName(),
                inv.getSpecialization(),
                inv.getAppointmentNo(),
                inv.getSlotStart(),
                inv.getConsultationFee(),
                inv.getDiscountAmount(),
                inv.getTaxAmount(),
                inv.getTotalAmount(),
                inv.getStatus(),
                inv.getDiscountApprovedBy(),
                inv.getIssuedAt(),
                inv.getVersion(),
                payments
        );
    }

    private PaymentResponse toPaymentResponse(Payment p) {
        return new PaymentResponse(
                p.getId(),
                p.getInvoice().getId(),
                p.getAmount(),
                p.getMethod(),
                p.getTransactionRef(),
                p.getReceivedBy(),
                p.getPaidAt()
        );
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
