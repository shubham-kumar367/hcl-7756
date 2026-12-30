package com.medidesk.scheduling.concurrency;

import com.medidesk.common.enums.Role;
import com.medidesk.scheduling.client.AuthDoctorGateway;
import com.medidesk.scheduling.client.AuthPatientResponse;
import com.medidesk.scheduling.dto.request.CreateFeedbackRequest;
import com.medidesk.scheduling.dto.response.DoctorRatingResponse;
import com.medidesk.scheduling.entity.Appointment;
import com.medidesk.scheduling.entity.Feedback;
import com.medidesk.scheduling.enums.AppointmentStatus;
import com.medidesk.scheduling.repository.AppointmentRepository;
import com.medidesk.scheduling.repository.DoctorRatingSummaryRepository;
import com.medidesk.scheduling.repository.FeedbackRepository;
import com.medidesk.scheduling.repository.StatusHistoryRepository;
import com.medidesk.scheduling.security.AuthenticatedUser;
import com.medidesk.scheduling.service.FeedbackService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
class FeedbackConcurrencyTest {

    @Container
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.0")
            .withDatabaseName("scheduling_db")
            .withUsername("test")
            .withPassword("test")
            .withStartupTimeout(Duration.ofSeconds(180));

    @DynamicPropertySource
    static void registerProps(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
        registry.add("spring.flyway.enabled", () -> "true");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("medidesk.scheduling.seed-enabled", () -> "false");
    }

    @Autowired
    private FeedbackService feedbackService;

    @Autowired
    private FeedbackRepository feedbackRepository;

    @Autowired
    private DoctorRatingSummaryRepository summaryRepository;

    @Autowired
    private AppointmentRepository appointmentRepository;

    @Autowired
    private StatusHistoryRepository statusHistoryRepository;

    @MockitoBean
    private AuthDoctorGateway authDoctorGateway;

    private List<Long> appointmentIds;

    @BeforeEach
    void setUp() {
        feedbackRepository.deleteAll();
        summaryRepository.deleteAll();
        statusHistoryRepository.deleteAll();
        appointmentRepository.deleteAll();

        appointmentIds = new ArrayList<>();
        LocalDateTime base = LocalDateTime.now().minusDays(2);
        for (int i = 0; i < 20; i++) {
            Appointment a = new Appointment();
            a.setAppointmentNo("APT-FB-" + String.format("%04d", i + 1));
            a.setDoctorId(1L);
            a.setPatientId(100L + i);
            a.setSlotStart(base.plusMinutes(i * 30L));
            a.setSlotEnd(base.plusMinutes(i * 30L + 20));
            a.setStatus(AppointmentStatus.COMPLETED);
            a.setFeeSnapshot(new BigDecimal("500.00"));
            a.setBookedBy(1000L + i);
            Appointment saved = appointmentRepository.saveAndFlush(a);
            appointmentIds.add(saved.getId());
        }

        when(authDoctorGateway.getPatientByUserId(anyLong())).thenAnswer(inv -> {
            long userId = inv.getArgument(0);
            long patientId = userId - 900L;
            return new AuthPatientResponse(patientId, userId, "Patient " + patientId, "p" + patientId + "@medidesk.test", true);
        });
    }

    @Test
    void twentyParallelFeedbackSubmissionsForSameDoctor_keepExactSummaryCountAndSum() throws Exception {
        int threads = 20;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger succeeded = new AtomicInteger();
        List<Throwable> errors = new CopyOnWriteArrayList<>();

        int expectedSum = 0;
        for (int i = 0; i < threads; i++) {
            int rating = (i % 5) + 1;
            expectedSum += rating;
            final Long apptId = appointmentIds.get(i);
            final long userId = 1000L + i;
            pool.submit(() -> {
                ready.countDown();
                try {
                    start.await(10, TimeUnit.SECONDS);
                    AuthenticatedUser actor = new AuthenticatedUser(userId, "p" + userId + "@medidesk.test", Role.PATIENT);
                    feedbackService.createFeedback(apptId, new CreateFeedbackRequest(rating, "Visit #" + apptId), actor);
                    succeeded.incrementAndGet();
                } catch (Throwable ex) {
                    errors.add(ex);
                }
            });
        }

        assertTrue(ready.await(15, TimeUnit.SECONDS));
        start.countDown();
        pool.shutdown();
        assertTrue(pool.awaitTermination(60, TimeUnit.SECONDS));

        assertEquals(20, succeeded.get(), "Unexpected errors: " + errors);
        var summary = summaryRepository.findById(1L).orElseThrow();
        assertEquals(20, summary.getRatingCount());
        assertEquals(expectedSum, summary.getRatingSum()); // 4 * (1+2+3+4+5) = 60
        assertEquals(4, summary.getCount1());
        assertEquals(4, summary.getCount2());
        assertEquals(4, summary.getCount3());
        assertEquals(4, summary.getCount4());
        assertEquals(4, summary.getCount5());
        assertEquals(new BigDecimal("3.00"), summary.getAverageRating());

        DoctorRatingResponse ratingResp = feedbackService.getDoctorRating(1L);
        assertEquals(new BigDecimal("3.0"), ratingResp.averageRating());
        assertEquals(20, ratingResp.ratingCount());
    }

    @Test
    void repositoryUniqueAppointmentConstraint_rejectsDuplicateFeedbackOnMysql() {
        Long apptId = appointmentIds.get(0);
        Feedback first = new Feedback();
        first.setAppointmentId(apptId);
        first.setDoctorId(1L);
        first.setPatientId(100L);
        first.setRating((byte) 5);
        feedbackRepository.saveAndFlush(first);

        Feedback duplicate = new Feedback();
        duplicate.setAppointmentId(apptId);
        duplicate.setDoctorId(1L);
        duplicate.setPatientId(100L);
        duplicate.setRating((byte) 4);
        assertThrows(DataIntegrityViolationException.class, () -> feedbackRepository.saveAndFlush(duplicate));
    }
}
