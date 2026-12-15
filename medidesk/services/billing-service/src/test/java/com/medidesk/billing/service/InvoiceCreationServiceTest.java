package com.medidesk.billing.service;

import com.medidesk.billing.entity.Invoice;
import com.medidesk.billing.entity.ProcessedEvent;
import com.medidesk.billing.enums.InvoiceStatus;
import com.medidesk.billing.messaging.InvoiceCreatedDomainEvent;
import com.medidesk.billing.repository.InvoiceRepository;
import com.medidesk.billing.repository.ProcessedEventRepository;
import com.medidesk.common.event.AppointmentEvent;
import com.medidesk.common.event.RabbitConstants;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InvoiceCreationServiceTest {

    @Mock
    private InvoiceRepository invoiceRepository;
    @Mock
    private ProcessedEventRepository processedEventRepository;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    private InvoiceCreationService creationService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(
                LocalDateTime.of(2026, 12, 10, 12, 0).toInstant(ZoneOffset.UTC),
                ZoneOffset.UTC
        );
        creationService = new InvoiceCreationService(
                invoiceRepository, processedEventRepository, eventPublisher, clock, new BigDecimal("5.0")
        );
    }

    @Test
    void handleAppointmentCompleted_createsInvoiceWithExactBigDecimalTax() {
        AppointmentEvent event = new AppointmentEvent(
                "evt-100",
                LocalDateTime.now(),
                RabbitConstants.APPOINTMENT_COMPLETED,
                42L,
                "APT-261210-ABC123",
                10L,
                1L,
                LocalDateTime.of(2026, 12, 11, 10, 0),
                new BigDecimal("500.00"),
                "Rohan Verma",
                "Dr. Vikram Sharma",
                "General Medicine"
        );

        when(processedEventRepository.existsById("evt-100")).thenReturn(false);
        when(invoiceRepository.findByAppointmentId(42L)).thenReturn(Optional.empty());
        when(invoiceRepository.saveAndFlush(any(Invoice.class))).thenAnswer(inv -> inv.getArgument(0));

        creationService.handleAppointmentCompleted(event);

        ArgumentCaptor<Invoice> invoiceCaptor = ArgumentCaptor.forClass(Invoice.class);
        verify(invoiceRepository).saveAndFlush(invoiceCaptor.capture());
        Invoice saved = invoiceCaptor.getValue();

        assertEquals(42L, saved.getAppointmentId());
        assertEquals("Rohan Verma", saved.getPatientName());
        assertEquals("Dr. Vikram Sharma", saved.getDoctorName());
        assertEquals("General Medicine", saved.getSpecialization());
        assertEquals("APT-261210-ABC123", saved.getAppointmentNo());
        assertEquals(LocalDateTime.of(2026, 12, 11, 10, 0), saved.getSlotStart());
        assertEquals(new BigDecimal("500.00"), saved.getConsultationFee());
        assertEquals(new BigDecimal("0.00"), saved.getDiscountAmount());
        assertEquals(new BigDecimal("25.00"), saved.getTaxAmount());
        assertEquals(new BigDecimal("525.00"), saved.getTotalAmount());
        assertEquals(InvoiceStatus.PENDING, saved.getStatus());
        verify(processedEventRepository).saveAndFlush(any(ProcessedEvent.class));
        verify(eventPublisher).publishEvent(any(InvoiceCreatedDomainEvent.class));
    }

    @Test
    void handleAppointmentCompleted_duplicateEventId_isIgnored() {
        AppointmentEvent event = new AppointmentEvent(
                "evt-100", LocalDateTime.now(), RabbitConstants.APPOINTMENT_COMPLETED,
                42L, "APT-1", 10L, 1L, LocalDateTime.now(), new BigDecimal("500.00")
        );
        when(processedEventRepository.existsById("evt-100")).thenReturn(true);

        creationService.handleAppointmentCompleted(event);

        verify(invoiceRepository, never()).saveAndFlush(any());
    }

    @Test
    void handleAppointmentCompleted_existingAppointmentIdWithNewEventId_isIgnored() {
        AppointmentEvent event = new AppointmentEvent(
                "evt-101", LocalDateTime.now(), RabbitConstants.APPOINTMENT_COMPLETED,
                42L, "APT-1", 10L, 1L, LocalDateTime.now(), new BigDecimal("500.00")
        );
        when(processedEventRepository.existsById("evt-101")).thenReturn(false);
        when(invoiceRepository.findByAppointmentId(42L)).thenReturn(Optional.of(new Invoice()));

        creationService.handleAppointmentCompleted(event);

        verify(invoiceRepository, never()).saveAndFlush(any());
        verify(processedEventRepository).save(any(ProcessedEvent.class));
    }
}
