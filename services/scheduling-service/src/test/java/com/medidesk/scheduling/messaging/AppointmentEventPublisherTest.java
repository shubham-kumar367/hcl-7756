package com.medidesk.scheduling.messaging;

import com.medidesk.common.event.AppointmentEvent;
import com.medidesk.common.event.RabbitConstants;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AppointmentEventPublisherTest {

    @Mock
    private RabbitTemplate rabbitTemplate;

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
