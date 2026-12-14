package com.medidesk.notification.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.medidesk.common.event.InvoiceCreatedEvent;
import com.medidesk.common.event.RabbitConstants;
import com.medidesk.notification.exception.NotificationDeliveryException;
import com.medidesk.notification.service.NotificationService;
import com.rabbitmq.client.Channel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.retry.policy.SimpleRetryPolicy;
import org.springframework.retry.support.RetryTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationEventListenerTest {

    @Mock
    private NotificationService notificationService;
    @Mock
    private Channel channel;

    @Test
    void onInvoiceCreated_whenServiceThrowsRepeatedly_retriesThenNacksToDlq() throws Exception {
        RetryTemplate retryTemplate = new RetryTemplate();
        SimpleRetryPolicy policy = new SimpleRetryPolicy();
        policy.setMaxAttempts(2);
        retryTemplate.setRetryPolicy(policy);

        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        NotificationEventListener listener = new NotificationEventListener(notificationService, retryTemplate, mapper);

        InvoiceCreatedEvent event = new InvoiceCreatedEvent(
                "evt-1", LocalDateTime.now(), 5L, "INV-1", 10L, 1L, 1L, new BigDecimal("525.00"), "Rohan"
        );
        byte[] bytes = mapper.writeValueAsBytes(event);
        doThrow(new NotificationDeliveryException("SMTP down", null))
                .when(notificationService).handleInvoiceCreatedEvent(any());

        listener.onDomainEvent(bytes, channel, 7L, RabbitConstants.INVOICE_CREATED, "corr-1");

        verify(notificationService, times(2)).handleInvoiceCreatedEvent(any());
        verify(channel).basicNack(7L, false, false);
        verify(channel, never()).basicAck(anyLong(), anyBoolean());
    }
}
