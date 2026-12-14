package com.medidesk.billing.service;

import com.medidesk.billing.entity.Invoice;
import com.medidesk.billing.entity.ProcessedEvent;
import com.medidesk.billing.enums.InvoiceStatus;
import com.medidesk.billing.messaging.InvoiceCreatedDomainEvent;
import com.medidesk.billing.repository.InvoiceRepository;
import com.medidesk.billing.repository.ProcessedEventRepository;
import com.medidesk.billing.util.InvoiceNumberGenerator;
import com.medidesk.common.event.AppointmentEvent;
import com.medidesk.common.event.InvoiceCreatedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class InvoiceCreationService {

    private static final Logger log = LoggerFactory.getLogger(InvoiceCreationService.class);
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final InvoiceRepository invoiceRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;
    private final BigDecimal taxPercentage;

    public InvoiceCreationService(InvoiceRepository invoiceRepository,
                                  ProcessedEventRepository processedEventRepository,
                                  ApplicationEventPublisher eventPublisher,
                                  Clock clock,
                                  @Value("${medidesk.billing.tax-percentage:5.0}") BigDecimal taxPercentage) {
        this.invoiceRepository = invoiceRepository;
        this.processedEventRepository = processedEventRepository;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
        this.taxPercentage = taxPercentage;
    }

    @Transactional
    public void handleAppointmentCompleted(AppointmentEvent event) {
        if (event == null
                || event.eventId() == null || event.eventId().isBlank()
                || event.appointmentId() == null
                || event.patientId() == null
                || event.doctorId() == null
                || event.amount() == null
                || event.amount().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Invalid appointment.completed event payload");
        }

        if (processedEventRepository.existsById(event.eventId())) {
            log.info("Duplicate event ignored by processed_events: eventId={}", event.eventId());
            return;
        }

        if (invoiceRepository.findByAppointmentId(event.appointmentId()).isPresent()) {
            log.info("Invoice already exists for appointmentId={}; recording eventId={}",
                    event.appointmentId(), event.eventId());
            processedEventRepository.save(new ProcessedEvent(event.eventId()));
            return;
        }

        BigDecimal fee = event.amount().setScale(2, RoundingMode.HALF_UP);
        BigDecimal discount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal tax = calculateTax(fee, discount);
        BigDecimal total = fee.subtract(discount).add(tax).setScale(2, RoundingMode.HALF_UP);

        Invoice invoice = new Invoice();
        invoice.setInvoiceNo(InvoiceNumberGenerator.generate(LocalDate.now(clock)));
        invoice.setAppointmentId(event.appointmentId());
        invoice.setPatientId(event.patientId());
        invoice.setDoctorId(event.doctorId());
        invoice.setPatientName(truncateToNull(event.patientName(), 100));
        invoice.setDoctorName(truncateToNull(event.doctorName(), 100));
        invoice.setSpecialization(truncateToNull(event.specialization(), 80));
        invoice.setAppointmentNo(truncateToNull(event.appointmentNo(), 24));
        invoice.setSlotStart(event.slotStart());
        invoice.setConsultationFee(fee);
        invoice.setDiscountAmount(discount);
        invoice.setTaxAmount(tax);
        invoice.setTotalAmount(total);
        invoice.setStatus(InvoiceStatus.PENDING);

        try {
            Invoice saved = invoiceRepository.saveAndFlush(invoice);
            processedEventRepository.saveAndFlush(new ProcessedEvent(event.eventId()));
            eventPublisher.publishEvent(new InvoiceCreatedDomainEvent(new InvoiceCreatedEvent(
                    UUID.randomUUID().toString(),
                    LocalDateTime.now(clock),
                    saved.getId(),
                    saved.getInvoiceNo(),
                    saved.getAppointmentId(),
                    saved.getPatientId(),
                    saved.getDoctorId(),
                    saved.getTotalAmount(),
                    saved.getPatientName()
            )));
            log.info("Created invoice {} for appointmentId={} total={}",
                    saved.getInvoiceNo(), event.appointmentId(), total);
        } catch (DataIntegrityViolationException ex) {
            if (processedEventRepository.existsById(event.eventId())
                    || invoiceRepository.findByAppointmentId(event.appointmentId()).isPresent()) {
                log.info("Concurrent duplicate event handled idempotently: eventId={} appointmentId={}",
                        event.eventId(), event.appointmentId());
                return;
            }
            throw ex;
        }
    }

    public BigDecimal calculateTax(BigDecimal fee, BigDecimal discount) {
        BigDecimal taxable = fee.subtract(discount).max(BigDecimal.ZERO);
        return taxable.multiply(taxPercentage)
                .divide(HUNDRED, 2, RoundingMode.HALF_UP);
    }

    private String truncateToNull(String value, int maxLen) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        return trimmed.length() <= maxLen ? trimmed : trimmed.substring(0, maxLen);
    }
}
