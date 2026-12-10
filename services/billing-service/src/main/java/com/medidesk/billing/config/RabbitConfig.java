package com.medidesk.billing.config;

import com.medidesk.common.event.RabbitConstants;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.support.converter.DefaultJackson2JavaTypeMapper;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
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
    public static final String APPOINTMENT_COMPLETED_QUEUE = "billing.appointment.completed.queue";
    public static final String APPOINTMENT_COMPLETED_DLQ = "billing.appointment.completed.dlq";

    @Bean
    public TopicExchange medideskEventsExchange() {
        return new TopicExchange(RabbitConstants.EXCHANGE_NAME, true, false);
    }

    @Bean
    public DirectExchange deadLetterExchange() {
        return new DirectExchange(DLX_NAME, true, false);
    }

    @Bean
    public Queue appointmentCompletedQueue() {
        return QueueBuilder.durable(APPOINTMENT_COMPLETED_QUEUE)
                .withArgument("x-dead-letter-exchange", DLX_NAME)
                .withArgument("x-dead-letter-routing-key", APPOINTMENT_COMPLETED_DLQ)
                .build();
    }

    @Bean
    public Queue appointmentCompletedDlq() {
        return QueueBuilder.durable(APPOINTMENT_COMPLETED_DLQ).build();
    }

    @Bean
    public Binding appointmentCompletedBinding(Queue appointmentCompletedQueue,
                                             TopicExchange medideskEventsExchange) {
        return BindingBuilder.bind(appointmentCompletedQueue)
                .to(medideskEventsExchange)
                .with(RabbitConstants.APPOINTMENT_COMPLETED);
    }

    @Bean
    public Binding appointmentCompletedDlqBinding(Queue appointmentCompletedDlq,
                                                DirectExchange deadLetterExchange) {
        return BindingBuilder.bind(appointmentCompletedDlq)
                .to(deadLetterExchange)
                .with(APPOINTMENT_COMPLETED_DLQ);
    }

    @Bean
    public MessageConverter jacksonMessageConverter() {
        Jackson2JsonMessageConverter converter = new Jackson2JsonMessageConverter();
        DefaultJackson2JavaTypeMapper typeMapper = new DefaultJackson2JavaTypeMapper();
        typeMapper.setTrustedPackages("com.medidesk.common.event", "java.util", "java.lang");
        converter.setJavaTypeMapper(typeMapper);
        return converter;
    }

    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            ConnectionFactory connectionFactory) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        // Pass raw body bytes to AppointmentEventListener so malformed JSON is nacked to DLQ cleanly
        factory.setMessageConverter(new MessageConverter() {
            @Override
            public Message toMessage(Object object, MessageProperties messageProperties) throws MessageConversionException {
                throw new MessageConversionException("Outbound conversion is not supported on listener factory");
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
    public RetryTemplate billingRetryTemplate(
            @Value("${medidesk.billing.retry.max-attempts:3}") int maxAttempts,
            @Value("${medidesk.billing.retry.initial-interval-ms:200}") long initialIntervalMs,
            @Value("${medidesk.billing.retry.multiplier:2.0}") double multiplier,
            @Value("${medidesk.billing.retry.max-interval-ms:2000}") long maxIntervalMs) {
        RetryTemplate template = new RetryTemplate();
        SimpleRetryPolicy retryPolicy = new SimpleRetryPolicy();
        retryPolicy.setMaxAttempts(maxAttempts);

        ExponentialBackOffPolicy backOff = new ExponentialBackOffPolicy();
        backOff.setInitialInterval(initialIntervalMs);
        backOff.setMultiplier(multiplier);
        backOff.setMaxInterval(maxIntervalMs);

        template.setRetryPolicy(retryPolicy);
        template.setBackOffPolicy(backOff);
        return template;
    }
}
