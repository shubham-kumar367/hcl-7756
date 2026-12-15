package com.medidesk.billing.messaging;

import com.medidesk.billing.config.RabbitConfig;
import com.medidesk.billing.entity.Invoice;
import com.medidesk.billing.enums.InvoiceStatus;
import com.medidesk.billing.repository.InvoiceRepository;
import com.medidesk.billing.repository.PaymentRepository;
import com.medidesk.billing.repository.ProcessedEventRepository;
import com.medidesk.common.event.AppointmentEvent;
import com.medidesk.common.event.RabbitConstants;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
class BillingMessagingIntegrationTest {

    @Container
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.0")
            .withDatabaseName("billing_db")
            .withUsername("test")
            .withPassword("test")
            .withStartupTimeout(Duration.ofSeconds(180));

    @Container
    static final RabbitMQContainer RABBITMQ = new RabbitMQContainer("rabbitmq:3-management")
            .withStartupTimeout(Duration.ofSeconds(180));

    @DynamicPropertySource
    static void registerProps(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
        registry.add("spring.flyway.enabled", () -> "true");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("spring.rabbitmq.host", RABBITMQ::getHost);
        registry.add("spring.rabbitmq.port", RABBITMQ::getAmqpPort);
        registry.add("spring.rabbitmq.username", RABBITMQ::getAdminUsername);
        registry.add("spring.rabbitmq.password", RABBITMQ::getAdminPassword);
        registry.add("medidesk.billing.seed-enabled", () -> "false");
    }

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Autowired
    private InvoiceRepository invoiceRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private ProcessedEventRepository processedEventRepository;

    @BeforeEach
    void cleanDbAndDlq() {
        paymentRepository.deleteAll();
        invoiceRepository.deleteAll();
        processedEventRepository.deleteAll();
        while (rabbitTemplate.receive(RabbitConfig.APPOINTMENT_COMPLETED_DLQ) != null) {
            // drain DLQ before each test
        }
    }

    @Test
    void duplicateAppointmentCompletedEvent_createsOnlyOneInvoice() throws Exception {
        AppointmentEvent event = new AppointmentEvent(
                "evt-duplicate-001",
                LocalDateTime.now(),
                RabbitConstants.APPOINTMENT_COMPLETED,
                701L,
                "APT-261210-DUP001",
                20L,
                1L,
                LocalDateTime.now().plusDays(1),
                new BigDecimal("500.00")
        );

        // Deliver the exact same event twice
        rabbitTemplate.convertAndSend(RabbitConstants.EXCHANGE_NAME, RabbitConstants.APPOINTMENT_COMPLETED, event);
        rabbitTemplate.convertAndSend(RabbitConstants.EXCHANGE_NAME, RabbitConstants.APPOINTMENT_COMPLETED, event);

        // Deliver a second distinct eventId for the same appointmentId
        AppointmentEvent sameApptNewEvent = new AppointmentEvent(
                "evt-duplicate-002",
                LocalDateTime.now(),
                RabbitConstants.APPOINTMENT_COMPLETED,
                701L,
                "APT-261210-DUP001",
                20L,
                1L,
                LocalDateTime.now().plusDays(1),
                new BigDecimal("500.00")
        );
        rabbitTemplate.convertAndSend(RabbitConstants.EXCHANGE_NAME, RabbitConstants.APPOINTMENT_COMPLETED, sameApptNewEvent);

        // Wait for both processed_events to be recorded
        long deadline = System.currentTimeMillis() + Duration.ofSeconds(15).toMillis();
        while (System.currentTimeMillis() < deadline) {
            if (processedEventRepository.existsById("evt-duplicate-001")
                    && processedEventRepository.existsById("evt-duplicate-002")) {
                break;
            }
            Thread.sleep(150);
        }

        List<Invoice> invoices = invoiceRepository.findAll();
        assertEquals(1, invoices.size(), "Duplicate events must create exactly one invoice");
        Invoice inv = invoices.get(0);
        assertEquals(701L, inv.getAppointmentId());
        assertEquals(new BigDecimal("500.00"), inv.getConsultationFee());
        assertEquals(new BigDecimal("25.00"), inv.getTaxAmount());
        assertEquals(new BigDecimal("525.00"), inv.getTotalAmount());
        assertEquals(InvoiceStatus.PENDING, inv.getStatus());
        assertTrue(processedEventRepository.existsById("evt-duplicate-001"));
        assertTrue(processedEventRepository.existsById("evt-duplicate-002"));
    }

    @Test
    void failingMessage_retriesAndLandsInDeadLetterQueue() {
        AppointmentEvent invalidAmountEvent = new AppointmentEvent(
                "evt-poison-001",
                LocalDateTime.now(),
                RabbitConstants.APPOINTMENT_COMPLETED,
                808L,
                "APT-261210-BAD001",
                20L,
                1L,
                LocalDateTime.now().plusDays(1),
                new BigDecimal("-50.00")
        );

        rabbitTemplate.convertAndSend(
                RabbitConstants.EXCHANGE_NAME,
                RabbitConstants.APPOINTMENT_COMPLETED,
                invalidAmountEvent
        );

        Message dlqMessage = rabbitTemplate.receive(RabbitConfig.APPOINTMENT_COMPLETED_DLQ, 15_000);
        assertNotNull(dlqMessage, "Failed message must be routed to the dead-letter queue");
        assertTrue(new String(dlqMessage.getBody(), StandardCharsets.UTF_8).contains("evt-poison-001"));
        assertEquals(0L, invoiceRepository.count());

        // Also verify unparseable poison JSON lands in DLQ
        MessageProperties props = new MessageProperties();
        props.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        Message malformed = new Message("{not-valid-json".getBytes(StandardCharsets.UTF_8), props);
        rabbitTemplate.send(RabbitConstants.EXCHANGE_NAME, RabbitConstants.APPOINTMENT_COMPLETED, malformed);

        Message dlqMalformed = rabbitTemplate.receive(RabbitConfig.APPOINTMENT_COMPLETED_DLQ, 10_000);
        assertNotNull(dlqMalformed, "Malformed JSON message must land in the DLQ");
    }
}
