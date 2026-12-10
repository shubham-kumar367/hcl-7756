package com.medidesk.scheduling.messaging;

import com.medidesk.common.event.RabbitConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class AppointmentEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(AppointmentEventPublisher.class);

    private final RabbitTemplate rabbitTemplate;

    public AppointmentEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onAppointmentDomainEvent(AppointmentDomainEvent event) {
        try {
            rabbitTemplate.convertAndSend(RabbitConstants.EXCHANGE_NAME, event.routingKey(), event.payload());
            log.info("Published event routingKey={} eventId={} appointmentId={}",
                    event.routingKey(), event.payload().eventId(), event.payload().appointmentId());
        } catch (AmqpException ex) {
            // Transaction is already committed; log clearly so failure is observable (outbox pattern solves this in future work)
            log.error("Failed to publish RabbitMQ event routingKey={} eventId={} appointmentId={}: {}",
                    event.routingKey(), event.payload().eventId(), event.payload().appointmentId(), ex.getMessage());
        }
    }
}
