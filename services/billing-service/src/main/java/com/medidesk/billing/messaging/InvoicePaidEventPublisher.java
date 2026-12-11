package com.medidesk.billing.messaging;

import com.medidesk.common.constants.Headers;
import com.medidesk.common.event.RabbitConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class InvoicePaidEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(InvoicePaidEventPublisher.class);

    private final RabbitTemplate rabbitTemplate;

    public InvoicePaidEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onInvoicePaid(InvoicePaidDomainEvent domainEvent) {
        String correlationId = MDC.get(Headers.CORRELATION_ID_MDC_KEY);
        try {
            if (correlationId != null && !correlationId.isBlank()) {
                rabbitTemplate.convertAndSend(
                        RabbitConstants.EXCHANGE_NAME,
                        RabbitConstants.INVOICE_PAID,
                        domainEvent.payload(),
                        message -> {
                            message.getMessageProperties().setHeader(Headers.CORRELATION_ID_HEADER, correlationId);
                            return message;
                        }
                );
            } else {
                rabbitTemplate.convertAndSend(
                        RabbitConstants.EXCHANGE_NAME,
                        RabbitConstants.INVOICE_PAID,
                        domainEvent.payload()
                );
            }
            log.info("Published invoice.paid eventId={} invoiceId={}",
                    domainEvent.payload().eventId(), domainEvent.payload().invoiceId());
        } catch (AmqpException ex) {
            log.error("Failed to publish invoice.paid eventId={}: {}",
                    domainEvent.payload().eventId(), ex.getMessage());
        }
    }
}
