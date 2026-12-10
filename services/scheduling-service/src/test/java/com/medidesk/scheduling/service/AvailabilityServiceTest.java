package com.medidesk.scheduling.service;

import com.medidesk.common.enums.Role;
import com.medidesk.scheduling.client.AuthDoctorGateway;
import com.medidesk.scheduling.client.AuthDoctorResponse;
import com.medidesk.scheduling.dto.request.CreateAvailabilityRequest;
import com.medidesk.scheduling.dto.response.AvailabilityResponse;
import com.medidesk.scheduling.entity.DoctorAvailability;
import com.medidesk.scheduling.exception.BusinessValidationException;
import com.medidesk.scheduling.exception.DuplicateResourceException;
import com.medidesk.scheduling.repository.AvailabilityRepository;
import com.medidesk.scheduling.security.AuthenticatedUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AvailabilityServiceTest {

    @Mock
    private AvailabilityRepository availabilityRepository;
    @Mock
    private AuthDoctorGateway authDoctorGateway;

    private AvailabilityService availabilityService;

    private final AuthDoctorResponse doctor = new AuthDoctorResponse(
            1L, 50L, "Dr. Sharma", "General Medicine", new BigDecimal("500.00"), true
    );

    @BeforeEach
    void setUp() {
        availabilityService = new AvailabilityService(availabilityRepository, authDoctorGateway);
    }

    @Test
    void addAvailability_ownDoctor_succeeds() {
        when(authDoctorGateway.getDoctor(1L)).thenReturn(doctor);
        when(availabilityRepository.findByDoctorIdAndDayOfWeekOrderByStartTimeAsc(1L, (byte) 1))
                .thenReturn(List.of());
        when(availabilityRepository.save(any(DoctorAvailability.class))).thenAnswer(inv -> {
            DoctorAvailability saved = inv.getArgument(0);
            saved.setId(9L);
            return saved;
        });

        AvailabilityResponse resp = availabilityService.addAvailability(
                1L,
                new CreateAvailabilityRequest(1, LocalTime.of(9, 0), LocalTime.of(12, 0), 30),
                new AuthenticatedUser(50L, "dr@medidesk.test", Role.DOCTOR)
        );

        assertEquals(9L, resp.id());
        assertEquals(30, resp.slotMinutes());
    }

    @Test
    void addAvailability_differentDoctor_throwsAccessDenied() {
        when(authDoctorGateway.getDoctor(1L)).thenReturn(doctor);

        assertThrows(AccessDeniedException.class, () -> availabilityService.addAvailability(
                1L,
                new CreateAvailabilityRequest(1, LocalTime.of(9, 0), LocalTime.of(12, 0), 30),
                new AuthenticatedUser(99L, "other@medidesk.test", Role.DOCTOR)
        ));
    }

    @Test
    void addAvailability_overlappingWindow_throwsConflict() {
        DoctorAvailability existing = new DoctorAvailability();
        existing.setStartTime(LocalTime.of(9, 0));
        existing.setEndTime(LocalTime.of(12, 0));

        when(authDoctorGateway.getDoctor(1L)).thenReturn(doctor);
        when(availabilityRepository.findByDoctorIdAndDayOfWeekOrderByStartTimeAsc(1L, (byte) 1))
                .thenReturn(List.of(existing));

        assertThrows(DuplicateResourceException.class, () -> availabilityService.addAvailability(
                1L,
                new CreateAvailabilityRequest(1, LocalTime.of(11, 0), LocalTime.of(13, 0), 30),
                new AuthenticatedUser(1L, "admin@medidesk.test", Role.ADMIN)
        ));
    }

    @Test
    void addAvailability_endBeforeStart_throwsValidationError() {
        when(authDoctorGateway.getDoctor(1L)).thenReturn(doctor);

        assertThrows(BusinessValidationException.class, () -> availabilityService.addAvailability(
                1L,
                new CreateAvailabilityRequest(1, LocalTime.of(14, 0), LocalTime.of(12, 0), 30),
                new AuthenticatedUser(1L, "admin@medidesk.test", Role.ADMIN)
        ));
    }
}
