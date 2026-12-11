package com.medidesk.scheduling.messaging;

import com.medidesk.common.constants.Headers;
import com.medidesk.common.event.AppointmentEvent;
import com.medidesk.common.event.RabbitConstants;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AppointmentEventPublisherTest {

    @Mock
    private RabbitTemplate rabbitTemplate;

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    @Test
    void onAppointmentDomainEvent_withCorrelationId_propagatesHeader() {
        MDC.put(Headers.CORRELATION_ID_MDC_KEY, "corr-rabbit-99");
        AppointmentEventPublisher publisher = new AppointmentEventPublisher(rabbitTemplate);
        AppointmentEvent payload = new AppointmentEvent(
                "evt-3", LocalDateTime.now(), RabbitConstants.APPOINTMENT_COMPLETED,
                12L, "APT-261210-CORR", 20L, 1L, LocalDateTime.now().plusDays(1), new BigDecimal("500.00")
        );

        publisher.onAppointmentDomainEvent(new AppointmentDomainEvent(RabbitConstants.APPOINTMENT_COMPLETED, payload));

        verify(rabbitTemplate).convertAndSend(
                eq(RabbitConstants.EXCHANGE_NAME),
                eq(RabbitConstants.APPOINTMENT_COMPLETED),
                eq(payload),
                any(MessagePostProcessor.class)
        );
    }

    @Test
    void onAppointmentDomainEvent_sendsToMedideskEventsExchange() {
        AppointmentEventPublisher publisher = new AppointmentEventPublisher(rabbitTemplate);
        AppointmentEvent payload = new AppointmentEvent(
                "evt-1",
                LocalDateTime.now(),
                RabbitConstants.APPOINTMENT_COMPLETED,
                10L,
                "APT-261210-ABC123",
                20L,
                1L,
                LocalDateTime.now().plusDays(1),
                new BigDecimal("500.00")
        );

        publisher.onAppointmentDomainEvent(new AppointmentDomainEvent(RabbitConstants.APPOINTMENT_COMPLETED, payload));

        verify(rabbitTemplate).convertAndSend(
                RabbitConstants.EXCHANGE_NAME,
                RabbitConstants.APPOINTMENT_COMPLETED,
                payload
        );
    }

    @Test
    void onAppointmentDomainEvent_whenBrokerDown_logsAndDoesNotThrow() {
        AppointmentEventPublisher publisher = new AppointmentEventPublisher(rabbitTemplate);
        AppointmentEvent payload = new AppointmentEvent(
                "evt-2",
                LocalDateTime.now(),
                RabbitConstants.APPOINTMENT_BOOKED,
                11L,
                "APT-261210-XYZ789",
                20L,
                1L,
                LocalDateTime.now().plusDays(1),
                new BigDecimal("500.00")
        );
        doThrow(new AmqpConnectException(new RuntimeException("Broker down")))
                .when(rabbitTemplate)
                .convertAndSend(RabbitConstants.EXCHANGE_NAME, RabbitConstants.APPOINTMENT_BOOKED, payload);

        assertDoesNotThrow(() ->
                publisher.onAppointmentDomainEvent(new AppointmentDomainEvent(RabbitConstants.APPOINTMENT_BOOKED, payload))
        );
    }
}
