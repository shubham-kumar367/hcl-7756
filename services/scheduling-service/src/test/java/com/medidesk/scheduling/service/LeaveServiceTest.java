package com.medidesk.scheduling.service;

import com.medidesk.common.enums.Role;
import com.medidesk.scheduling.client.AuthDoctorGateway;
import com.medidesk.scheduling.client.AuthDoctorResponse;
import com.medidesk.scheduling.dto.request.CreateLeaveRequest;
import com.medidesk.scheduling.dto.response.LeaveResponse;
import com.medidesk.scheduling.entity.DoctorLeave;
import com.medidesk.scheduling.exception.BusinessValidationException;
import com.medidesk.scheduling.exception.DuplicateResourceException;
import com.medidesk.scheduling.repository.LeaveRepository;
import com.medidesk.scheduling.security.AuthenticatedUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LeaveServiceTest {

    @Mock
    private LeaveRepository leaveRepository;
    @Mock
    private AuthDoctorGateway authDoctorGateway;

    private LeaveService leaveService;

    private final AuthDoctorResponse doctor = new AuthDoctorResponse(
            1L, 50L, "Dr. Sharma", "General Medicine", new BigDecimal("500.00"), true
    );

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(
                LocalDateTime.of(2026, 12, 10, 9, 0).toInstant(ZoneOffset.UTC),
                ZoneOffset.UTC
        );
        leaveService = new LeaveService(leaveRepository, authDoctorGateway, clock);
    }

    @Test
    void addLeave_futureDate_succeeds() {
        LocalDate date = LocalDate.of(2026, 12, 20);
        when(authDoctorGateway.getDoctor(1L)).thenReturn(doctor);
        when(leaveRepository.existsByDoctorIdAndLeaveDate(1L, date)).thenReturn(false);
        when(leaveRepository.save(any(DoctorLeave.class))).thenAnswer(inv -> {
            DoctorLeave saved = inv.getArgument(0);
            saved.setId(3L);
            return saved;
        });

        LeaveResponse resp = leaveService.addLeave(
                1L,
                new CreateLeaveRequest(date, "Conference"),
                new AuthenticatedUser(50L, "dr@medidesk.test", Role.DOCTOR)
        );

        assertEquals(3L, resp.id());
        assertEquals(date, resp.leaveDate());
    }

    @Test
    void addLeave_pastDate_throwsValidationException() {
        when(authDoctorGateway.getDoctor(1L)).thenReturn(doctor);

        assertThrows(BusinessValidationException.class, () -> leaveService.addLeave(
                1L,
                new CreateLeaveRequest(LocalDate.of(2026, 12, 9), "Past"),
                new AuthenticatedUser(50L, "dr@medidesk.test", Role.DOCTOR)
        ));
    }

    @Test
    void addLeave_duplicateDate_throwsConflict() {
        LocalDate date = LocalDate.of(2026, 12, 20);
        when(authDoctorGateway.getDoctor(1L)).thenReturn(doctor);
        when(leaveRepository.existsByDoctorIdAndLeaveDate(1L, date)).thenReturn(true);

        assertThrows(DuplicateResourceException.class, () -> leaveService.addLeave(
                1L,
                new CreateLeaveRequest(date, "Duplicate"),
                new AuthenticatedUser(1L, "admin@medidesk.test", Role.ADMIN)
        ));
    }
}
