package com.medidesk.notification.config;

import com.medidesk.common.event.RabbitConstants;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.support.converter.MessageConversionException;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.retry.backoff.ExponentialBackOffPolicy;
import org.springframework.retry.policy.SimpleRetryPolicy;
import org.springframework.retry.support.RetryTemplate;

@Configuration
public class RabbitConfig {

    public static final String DLX_NAME = "medidesk.dlx";
    public static final String NOTIFICATION_QUEUE = "notification.events.queue";
    public static final String NOTIFICATION_DLQ = "notification.events.dlq";

    @Bean
    public TopicExchange medideskEventsExchange() {
        return new TopicExchange(RabbitConstants.EXCHANGE_NAME, true, false);
    }

    @Bean
    public DirectExchange deadLetterExchange() {
        return new DirectExchange(DLX_NAME, true, false);
    }

    @Bean
    public Queue notificationEventsQueue() {
        return QueueBuilder.durable(NOTIFICATION_QUEUE)
                .withArgument("x-dead-letter-exchange", DLX_NAME)
                .withArgument("x-dead-letter-routing-key", NOTIFICATION_DLQ)
                .build();
    }

    @Bean
    public Queue notificationEventsDlq() {
        return QueueBuilder.durable(NOTIFICATION_DLQ).build();
    }

    @Bean
    public Binding appointmentBookedBinding(Queue notificationEventsQueue, TopicExchange medideskEventsExchange) {
        return BindingBuilder.bind(notificationEventsQueue).to(medideskEventsExchange).with(RabbitConstants.APPOINTMENT_BOOKED);
    }

    @Bean
    public Binding appointmentCancelledBinding(Queue notificationEventsQueue, TopicExchange medideskEventsExchange) {
        return BindingBuilder.bind(notificationEventsQueue).to(medideskEventsExchange).with(RabbitConstants.APPOINTMENT_CANCELLED);
    }

    @Bean
    public Binding appointmentReminderBinding(Queue notificationEventsQueue, TopicExchange medideskEventsExchange) {
        return BindingBuilder.bind(notificationEventsQueue).to(medideskEventsExchange).with(RabbitConstants.APPOINTMENT_REMINDER);
    }

    @Bean
    public Binding invoiceCreatedBinding(Queue notificationEventsQueue, TopicExchange medideskEventsExchange) {
        return BindingBuilder.bind(notificationEventsQueue).to(medideskEventsExchange).with(RabbitConstants.INVOICE_CREATED);
    }

    @Bean
    public Binding invoicePaidBinding(Queue notificationEventsQueue, TopicExchange medideskEventsExchange) {
        return BindingBuilder.bind(notificationEventsQueue).to(medideskEventsExchange).with(RabbitConstants.INVOICE_PAID);
    }

    @Bean
    public Binding notificationDlqBinding(Queue notificationEventsDlq, DirectExchange deadLetterExchange) {
        return BindingBuilder.bind(notificationEventsDlq).to(deadLetterExchange).with(NOTIFICATION_DLQ);
    }

    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(ConnectionFactory connectionFactory) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(new MessageConverter() {
            @Override
            public Message toMessage(Object object, MessageProperties messageProperties) throws MessageConversionException {
                throw new MessageConversionException("Outbound conversion not used on listener factory");
            }

            @Override
            public Object fromMessage(Message message) throws MessageConversionException {
                return message.getBody();
            }
        });
        factory.setAcknowledgeMode(AcknowledgeMode.MANUAL);
        factory.setDefaultRequeueRejected(false);
        return factory;
    }

    @Bean
    public RetryTemplate notificationRetryTemplate(
            @Value("${medidesk.notification.retry.max-attempts:3}") int maxAttempts,
            @Value("${medidesk.notification.retry.initial-interval-ms:200}") long initialIntervalMs,
            @Value("${medidesk.notification.retry.multiplier:2.0}") double multiplier,
            @Value("${medidesk.notification.retry.max-interval-ms:2000}") long maxIntervalMs) {
        RetryTemplate template = new RetryTemplate();
        SimpleRetryPolicy policy = new SimpleRetryPolicy();
        policy.setMaxAttempts(maxAttempts);

        ExponentialBackOffPolicy backOff = new ExponentialBackOffPolicy();
        backOff.setInitialInterval(initialIntervalMs);
        backOff.setMultiplier(multiplier);
        backOff.setMaxInterval(maxIntervalMs);

        template.setRetryPolicy(policy);
        template.setBackOffPolicy(backOff);
        return template;
    }
}
