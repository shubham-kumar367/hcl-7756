package com.medidesk.billing.service;

import com.medidesk.billing.client.AuthLookupGateway;
import com.medidesk.billing.client.AuthPatientResponse;
import com.medidesk.billing.dto.request.ApplyDiscountRequest;
import com.medidesk.billing.dto.request.RecordPaymentRequest;
import com.medidesk.billing.dto.response.InvoicePdfFile;
import com.medidesk.billing.dto.response.InvoiceResponse;
import com.medidesk.billing.entity.Invoice;
import com.medidesk.billing.entity.Payment;
import com.medidesk.billing.enums.InvoiceStatus;
import com.medidesk.billing.enums.PaymentMethod;
import com.medidesk.billing.exception.BusinessValidationException;
import com.medidesk.billing.exception.ConflictException;
import com.medidesk.billing.exception.TooManyRequestsException;
import com.medidesk.billing.messaging.InvoiceCreatedDomainEvent;
import com.medidesk.billing.messaging.InvoicePaidDomainEvent;
import com.medidesk.billing.repository.InvoiceRepository;
import com.medidesk.billing.repository.PaymentRepository;
import com.medidesk.billing.repository.ProcessedEventRepository;
import com.medidesk.billing.security.AuthenticatedUser;
import com.medidesk.common.enums.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InvoiceServiceTest {

    @Mock
    private InvoiceRepository invoiceRepository;
    @Mock
    private PaymentRepository paymentRepository;
    @Mock
    private ProcessedEventRepository processedEventRepository;
    @Mock
    private AuthLookupGateway authLookupGateway;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    private InvoiceService invoiceService;

    private final AuthenticatedUser receptionist = new AuthenticatedUser(2L, "reception@medidesk.test", Role.RECEPTIONIST);
    private final AuthenticatedUser admin = new AuthenticatedUser(1L, "admin@medidesk.test", Role.ADMIN);
    private final AuthenticatedUser patient = new AuthenticatedUser(10L, "patient@medidesk.test", Role.PATIENT);

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(
                LocalDateTime.of(2026, 12, 10, 12, 0).toInstant(ZoneOffset.UTC),
                ZoneOffset.UTC
        );
        InvoiceCreationService creationService = new InvoiceCreationService(
                invoiceRepository, processedEventRepository, eventPublisher, clock, new BigDecimal("5.0")
        );
        invoiceService = new InvoiceService(
                invoiceRepository,
                paymentRepository,
                creationService,
                new InvoicePdfService(),
                authLookupGateway,
                eventPublisher,
                clock,
                new BigDecimal("20.0")
        );
    }

    @Test
    void applyDiscount_receptionistWithin20Percent_recalculatesTaxAndTotal() {
        Invoice invoice = samplePendingInvoice();
        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(invoice));
        when(invoiceRepository.saveAndFlush(any(Invoice.class))).thenAnswer(inv -> inv.getArgument(0));
        when(paymentRepository.findByInvoiceIdOrderByPaidAtAscIdAsc(1L)).thenReturn(List.of());

        InvoiceResponse resp = invoiceService.applyDiscount(
                1L, new ApplyDiscountRequest(new BigDecimal("100.00")), receptionist
        );

        assertEquals(new BigDecimal("100.00"), resp.discountAmount());
        assertEquals(new BigDecimal("20.00"), resp.taxAmount());
        assertEquals(new BigDecimal("420.00"), resp.totalAmount());
        assertNull(resp.discountApprovedBy());
    }

    @Test
    void applyDiscount_receptionistAbove20Percent_throwsForbidden() {
        Invoice invoice = samplePendingInvoice();
        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(invoice));

        assertThrows(AccessDeniedException.class, () ->
                invoiceService.applyDiscount(1L, new ApplyDiscountRequest(new BigDecimal("150.00")), receptionist)
        );
    }

    @Test
    void applyDiscount_adminAbove20Percent_succeedsAndStoresApprover() {
        Invoice invoice = samplePendingInvoice();
        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(invoice));
        when(invoiceRepository.saveAndFlush(any(Invoice.class))).thenAnswer(inv -> inv.getArgument(0));
        when(paymentRepository.findByInvoiceIdOrderByPaidAtAscIdAsc(1L)).thenReturn(List.of());

        InvoiceResponse resp = invoiceService.applyDiscount(
                1L, new ApplyDiscountRequest(new BigDecimal("200.00")), admin
        );

        assertEquals(new BigDecimal("200.00"), resp.discountAmount());
        assertEquals(new BigDecimal("15.00"), resp.taxAmount());
        assertEquals(new BigDecimal("315.00"), resp.totalAmount());
        assertEquals(1L, resp.discountApprovedBy());
    }

    @Test
    void recordPayment_partialAmount_throwsValidationException() {
        Invoice invoice = samplePendingInvoice();
        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(invoice));

        assertThrows(BusinessValidationException.class, () ->
                invoiceService.recordPayment(1L, new RecordPaymentRequest(new BigDecimal("200.00"), PaymentMethod.UPI, "REF1"), receptionist)
        );
    }

    @Test
    void recordPayment_exactAmount_marksPaidAndPublishesEvent() {
        Invoice invoice = samplePendingInvoice();
        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(invoice));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> {
            Payment p = inv.getArgument(0);
            p.setId(9L);
            return p;
        });
        when(invoiceRepository.saveAndFlush(any(Invoice.class))).thenAnswer(inv -> inv.getArgument(0));
        when(paymentRepository.findByInvoiceIdOrderByPaidAtAscIdAsc(1L)).thenReturn(List.of());

        InvoiceResponse resp = invoiceService.recordPayment(
                1L, new RecordPaymentRequest(new BigDecimal("525.00"), PaymentMethod.CARD, "TXN-123"), receptionist
        );

        assertEquals(InvoiceStatus.PAID, resp.status());
        verify(eventPublisher).publishEvent(any(InvoicePaidDomainEvent.class));
    }

    @Test
    void recordPayment_alreadyPaidInvoice_throwsConflict() {
        Invoice invoice = samplePendingInvoice();
        invoice.setStatus(InvoiceStatus.PAID);
        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(invoice));

        assertThrows(ConflictException.class, () ->
                invoiceService.recordPayment(1L, new RecordPaymentRequest(new BigDecimal("525.00"), PaymentMethod.CASH, null), receptionist)
        );
    }

    @Test
    void getInvoice_otherPatient_throwsAccessDenied() {
        Invoice invoice = samplePendingInvoice();
        invoice.setPatientId(99L);
        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(invoice));
        when(authLookupGateway.getPatientByUserId(10L)).thenReturn(new AuthPatientResponse(20L, 10L, "Rohan", true));

        assertThrows(AccessDeniedException.class, () -> invoiceService.getInvoice(1L, patient));
    }

    @Test
    void generateInvoicePdf_ownerPatient_returnsPdfBytes() {
        Invoice invoice = samplePendingInvoice();
        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(invoice));
        when(authLookupGateway.getPatientByUserId(10L)).thenReturn(new AuthPatientResponse(20L, 10L, "Rohan", true));
        when(paymentRepository.findByInvoiceIdOrderByPaidAtAscIdAsc(1L)).thenReturn(List.of());

        InvoicePdfFile file = invoiceService.generateInvoicePdf(1L, patient);

        assertEquals("INV-261210-TEST01", file.invoiceNo());
        assertTrue(file.content().length > 500);
        assertEquals("%PDF", new String(file.content(), 0, 4));
    }

    @Test
    void resendInvoiceEmail_withinCooldown_throwsTooManyRequests() {
        Invoice invoice = samplePendingInvoice();
        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(invoice));

        invoiceService.resendInvoiceEmail(1L, receptionist);
        verify(eventPublisher).publishEvent(any(InvoiceCreatedDomainEvent.class));

        assertThrows(TooManyRequestsException.class, () ->
                invoiceService.resendInvoiceEmail(1L, receptionist)
        );
    }

    private Invoice samplePendingInvoice() {
        Invoice inv = new Invoice();
        inv.setId(1L);
        inv.setInvoiceNo("INV-261210-TEST01");
        inv.setAppointmentId(42L);
        inv.setPatientId(20L);
        inv.setDoctorId(1L);
        inv.setConsultationFee(new BigDecimal("500.00"));
        inv.setDiscountAmount(new BigDecimal("0.00"));
        inv.setTaxAmount(new BigDecimal("25.00"));
        inv.setTotalAmount(new BigDecimal("525.00"));
        inv.setStatus(InvoiceStatus.PENDING);
        return inv;
    }
}
