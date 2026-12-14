package com.medidesk.notification.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medidesk.common.constants.Headers;
import com.medidesk.common.event.AppointmentEvent;
import com.medidesk.common.event.InvoiceCreatedEvent;
import com.medidesk.common.event.InvoicePaidEvent;
import com.medidesk.common.event.RabbitConstants;
import com.medidesk.notification.config.RabbitConfig;
import com.medidesk.notification.service.NotificationService;
import com.rabbitmq.client.Channel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.retry.support.RetryTemplate;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class NotificationEventListener {

    private static final Logger log = LoggerFactory.getLogger(NotificationEventListener.class);

    private final NotificationService notificationService;
    private final RetryTemplate notificationRetryTemplate;
    private final ObjectMapper objectMapper;

    public NotificationEventListener(NotificationService notificationService,
                                     RetryTemplate notificationRetryTemplate,
                                     ObjectMapper objectMapper) {
        this.notificationService = notificationService;
        this.notificationRetryTemplate = notificationRetryTemplate;
        this.objectMapper = objectMapper;
    }

    @RabbitListener(
            queues = RabbitConfig.NOTIFICATION_QUEUE,
            containerFactory = "rabbitListenerContainerFactory"
    )
    public void onDomainEvent(byte[] payload,
                              Channel channel,
                              @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag,
                              @Header(AmqpHeaders.RECEIVED_ROUTING_KEY) String routingKey,
                              @Header(name = Headers.CORRELATION_ID_HEADER, required = false) String correlationId)
            throws IOException {
        if (correlationId != null && !correlationId.isBlank()) {
            MDC.put(Headers.CORRELATION_ID_MDC_KEY, correlationId);
        }
        try {
            notificationRetryTemplate.execute(context -> {
                if (RabbitConstants.INVOICE_CREATED.equals(routingKey)) {
                    InvoiceCreatedEvent event = objectMapper.readValue(payload, InvoiceCreatedEvent.class);
                    notificationService.handleInvoiceCreatedEvent(event);
                } else if (RabbitConstants.INVOICE_PAID.equals(routingKey)) {
                    InvoicePaidEvent event = objectMapper.readValue(payload, InvoicePaidEvent.class);
                    notificationService.handleInvoicePaidEvent(event);
                } else {
                    AppointmentEvent event = objectMapper.readValue(payload, AppointmentEvent.class);
                    notificationService.handleAppointmentEvent(routingKey, event);
                }
                return null;
            });
            channel.basicAck(deliveryTag, false);
        } catch (Exception ex) {
            log.error("Failed processing notification routingKey={} after retries; rejecting to DLQ", routingKey, ex);
            channel.basicNack(deliveryTag, false, false);
        } finally {
            MDC.remove(Headers.CORRELATION_ID_MDC_KEY);
        }
    }
}
