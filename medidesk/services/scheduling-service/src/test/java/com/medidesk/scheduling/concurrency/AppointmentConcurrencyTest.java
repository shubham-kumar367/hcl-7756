package com.medidesk.scheduling.concurrency;

import com.medidesk.common.enums.Role;
import com.medidesk.scheduling.client.AuthDoctorGateway;
import com.medidesk.scheduling.client.AuthDoctorResponse;
import com.medidesk.scheduling.client.AuthPatientResponse;
import com.medidesk.scheduling.dto.request.BookAppointmentRequest;
import com.medidesk.scheduling.dto.request.ChangeStatusRequest;
import com.medidesk.scheduling.dto.response.AppointmentResponse;
import com.medidesk.scheduling.entity.DoctorAvailability;
import com.medidesk.scheduling.enums.AppointmentStatus;
import com.medidesk.scheduling.exception.SlotAlreadyBookedException;
import com.medidesk.scheduling.repository.AppointmentRepository;
import com.medidesk.scheduling.repository.AvailabilityRepository;
import com.medidesk.scheduling.repository.LeaveRepository;
import com.medidesk.scheduling.repository.StatusHistoryRepository;
import com.medidesk.scheduling.security.AuthenticatedUser;
import com.medidesk.scheduling.service.AppointmentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
class AppointmentConcurrencyTest {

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
    private AppointmentService appointmentService;

    @Autowired
    private AppointmentRepository appointmentRepository;

    @Autowired
    private StatusHistoryRepository statusHistoryRepository;

    @Autowired
    private AvailabilityRepository availabilityRepository;

    @Autowired
    private LeaveRepository leaveRepository;

    @MockitoBean
    private AuthDoctorGateway authDoctorGateway;

    private LocalDateTime targetSlotStart;

    @BeforeEach
    void setUp() {
        statusHistoryRepository.deleteAll();
        appointmentRepository.deleteAll();
        leaveRepository.deleteAll();
        availabilityRepository.deleteAll();

        LocalDate tomorrow = LocalDate.now().plusDays(1);
        targetSlotStart = LocalDateTime.of(tomorrow, LocalTime.of(10, 0));

        DoctorAvailability availability = new DoctorAvailability();
        availability.setDoctorId(1L);
        availability.setDayOfWeek((byte) tomorrow.getDayOfWeek().getValue());
        availability.setStartTime(LocalTime.of(9, 0));
        availability.setEndTime(LocalTime.of(13, 0));
        availability.setSlotMinutes(30);
        availabilityRepository.save(availability);

        when(authDoctorGateway.getDoctor(1L)).thenReturn(
                new AuthDoctorResponse(1L, 10L, "Dr. Sharma", "General Medicine", new BigDecimal("500.00"), true)
        );
        when(authDoctorGateway.getPatient(anyLong())).thenAnswer(inv -> {
            long pid = inv.getArgument(0);
            return new AuthPatientResponse(pid, 1000L + pid, "Patient " + pid, "p" + pid + "@medidesk.test", true);
        });
    }

    @Test
    void tenConcurrentBookingsForSameSlot_exactlyOneWinsAndNineGet409() throws Exception {
        int threads = 10;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger successes = new AtomicInteger();
        AtomicInteger conflicts = new AtomicInteger();
        List<Throwable> unexpectedErrors = new CopyOnWriteArrayList<>();

        AuthenticatedUser receptionist = new AuthenticatedUser(2L, "reception@medidesk.local", Role.RECEPTIONIST);

        List<Future<?>> futures = new ArrayList<>();
        for (int i = 1; i <= threads; i++) {
            final long patientId = i;
            futures.add(pool.submit(() -> {
                ready.countDown();
                try {
                    start.await();
                    appointmentService.bookAppointment(
                            new BookAppointmentRequest(1L, patientId, targetSlotStart, "Concurrent test"),
                            receptionist
                    );
                    successes.incrementAndGet();
                } catch (SlotAlreadyBookedException expected) {
                    conflicts.incrementAndGet();
                } catch (Throwable other) {
                    unexpectedErrors.add(other);
                }
            }));
        }

        assertTrue(ready.await(10, TimeUnit.SECONDS));
        start.countDown();
        for (Future<?> f : futures) {
            f.get(30, TimeUnit.SECONDS);
        }
        pool.shutdown();

        assertTrue(unexpectedErrors.isEmpty(), "Unexpected errors: " + unexpectedErrors);
        assertEquals(1, successes.get(), "Exactly one booking must win");
        assertEquals(9, conflicts.get(), "Nine concurrent bookings must fail with conflict");
        assertEquals(1L, appointmentRepository.count());
    }

    @Test
    void cancelledSlot_freesUniqueSlotLockInMySQL8AndAllowsRebooking() {
        AuthenticatedUser receptionist = new AuthenticatedUser(2L, "reception@medidesk.local", Role.RECEPTIONIST);

        AppointmentResponse first = appointmentService.bookAppointment(
                new BookAppointmentRequest(1L, 1L, targetSlotStart, "Initial booking"),
                receptionist
        );

        appointmentService.changeStatus(
                first.id(),
                new ChangeStatusRequest(AppointmentStatus.CANCELLED, "Patient cancelled"),
                receptionist
        );

        AppointmentResponse rebooked = appointmentService.bookAppointment(
                new BookAppointmentRequest(1L, 2L, targetSlotStart, "Rebooked after cancellation"),
                receptionist
        );

        assertNotNull(rebooked.id());
        assertNotEquals(first.id(), rebooked.id());
        assertEquals(AppointmentStatus.BOOKED, rebooked.status());
        assertEquals(2L, appointmentRepository.count());
    }
}
