package com.medidesk.billing.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medidesk.billing.config.RabbitConfig;
import com.medidesk.billing.service.InvoiceCreationService;
import com.medidesk.common.constants.Headers;
import com.medidesk.common.event.AppointmentEvent;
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
public class AppointmentEventListener {

    private static final Logger log = LoggerFactory.getLogger(AppointmentEventListener.class);

    private final InvoiceCreationService invoiceCreationService;
    private final RetryTemplate billingRetryTemplate;
    private final ObjectMapper objectMapper;

    public AppointmentEventListener(InvoiceCreationService invoiceCreationService,
                                      RetryTemplate billingRetryTemplate,
                                      ObjectMapper objectMapper) {
        this.invoiceCreationService = invoiceCreationService;
        this.billingRetryTemplate = billingRetryTemplate;
        this.objectMapper = objectMapper;
    }

    @RabbitListener(
            queues = RabbitConfig.APPOINTMENT_COMPLETED_QUEUE,
            containerFactory = "rabbitListenerContainerFactory"
    )
    public void onAppointmentCompleted(byte[] payload,
                                       Channel channel,
                                       @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag,
                                       @Header(name = Headers.CORRELATION_ID_HEADER, required = false) String correlationId)
            throws IOException {
        if (correlationId != null && !correlationId.isBlank()) {
            MDC.put(Headers.CORRELATION_ID_MDC_KEY, correlationId);
        }
        try {
            AppointmentEvent event;
            try {
                event = objectMapper.readValue(payload, AppointmentEvent.class);
            } catch (Exception parseEx) {
                log.error("Unparseable appointment.completed message; rejecting to DLQ", parseEx);
                channel.basicNack(deliveryTag, false, false);
                return;
            }

            try {
                billingRetryTemplate.execute(context -> {
                    invoiceCreationService.handleAppointmentCompleted(event);
                    return null;
                });
                channel.basicAck(deliveryTag, false);
            } catch (Exception ex) {
                log.error("Failed processing appointment.completed eventId={} after retries; rejecting to DLQ",
                        event != null ? event.eventId() : "null", ex);
                channel.basicNack(deliveryTag, false, false);
            }
        } finally {
            MDC.remove(Headers.CORRELATION_ID_MDC_KEY);
        }
    }
}
