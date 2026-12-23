package com.medidesk.auth.service;

import com.medidesk.auth.dto.response.UserProfileResponse;
import com.medidesk.auth.entity.Doctor;
import com.medidesk.auth.entity.Patient;
import com.medidesk.auth.entity.User;
import com.medidesk.auth.enums.Gender;
import com.medidesk.auth.exception.BadRequestException;
import com.medidesk.auth.exception.ResourceNotFoundException;
import com.medidesk.auth.repository.DoctorRepository;
import com.medidesk.auth.repository.PatientRepository;
import com.medidesk.auth.repository.UserRepository;
import com.medidesk.common.enums.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminUserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PatientRepository patientRepository;

    @Mock
    private DoctorRepository doctorRepository;

    private AdminUserService adminUserService;

    @BeforeEach
    void setUp() {
        UserService userService = new UserService(userRepository, patientRepository, doctorRepository);
        adminUserService = new AdminUserService(userRepository, patientRepository, doctorRepository, userService);
    }

    @Test
    void listUsers_enrichesPatientAndDoctorProfilesWithoutExtraQueriesPerRow() {
        User patientUser = buildUser(5L, "Rohan Verma", "patient@medidesk.test", Role.PATIENT, true);
        Patient patient = new Patient();
        patient.setId(1L);
        patient.setUser(patientUser);
        patient.setDateOfBirth(LocalDate.of(1996, 5, 14));
        patient.setGender(Gender.MALE);
        patient.setEmergencyContact("9800000099");

        User doctorUser = buildUser(3L, "Dr. Ananya Sharma", "doctor@medidesk.test", Role.DOCTOR, true);
        Doctor doctor = new Doctor();
        doctor.setId(2L);
        doctor.setUser(doctorUser);
        doctor.setSpecialization("Cardiology");
        doctor.setConsultationFee(new BigDecimal("600.00"));
        doctor.setActive(true);

        when(userRepository.searchUsers(null, true, "medidesk", PageRequest.of(0, 10)))
                .thenReturn(new PageImpl<>(List.of(patientUser, doctorUser)));
        when(patientRepository.findByUserIdIn(List.of(5L))).thenReturn(List.of(patient));
        when(doctorRepository.findByUserIdIn(List.of(3L))).thenReturn(List.of(doctor));

        Page<UserProfileResponse> page = adminUserService.listUsers(
                null, true, " medidesk ", PageRequest.of(0, 10)
        );

        assertEquals(2, page.getTotalElements());
        UserProfileResponse first = page.getContent().get(0);
        assertEquals(Role.PATIENT, first.role());
        assertNotNull(first.patientProfile());
        assertEquals(Gender.MALE, first.patientProfile().gender());

        UserProfileResponse second = page.getContent().get(1);
        assertEquals(Role.DOCTOR, second.role());
        assertNotNull(second.doctorProfile());
        assertEquals("Cardiology", second.doctorProfile().specialization());
    }

    @Test
    void updateUserStatus_deactivatesPatientAccount() {
        User patientUser = buildUser(5L, "Rohan Verma", "patient@medidesk.test", Role.PATIENT, true);
        Patient patient = new Patient();
        patient.setId(1L);
        patient.setUser(patientUser);
        patient.setDateOfBirth(LocalDate.of(1996, 5, 14));
        patient.setGender(Gender.MALE);

        when(userRepository.findById(5L)).thenReturn(Optional.of(patientUser));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(patientRepository.findByUserId(5L)).thenReturn(Optional.of(patient));

        UserProfileResponse res = adminUserService.updateUserStatus(5L, false, 1L);

        assertFalse(res.active());
        assertFalse(patientUser.getActive());
        assertNotNull(res.patientProfile());
    }

    @Test
    void updateUserStatus_syncsDoctorProfileWhenTogglingDoctorAccount() {
        User doctorUser = buildUser(3L, "Dr. Ananya Sharma", "doctor@medidesk.test", Role.DOCTOR, true);
        Doctor doctor = new Doctor();
        doctor.setId(2L);
        doctor.setUser(doctorUser);
        doctor.setSpecialization("Cardiology");
        doctor.setConsultationFee(new BigDecimal("600.00"));
        doctor.setActive(true);

        when(userRepository.findById(3L)).thenReturn(Optional.of(doctorUser));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(doctorRepository.findByUserId(3L)).thenReturn(Optional.of(doctor));
        when(doctorRepository.save(any(Doctor.class))).thenAnswer(inv -> inv.getArgument(0));

        UserProfileResponse res = adminUserService.updateUserStatus(3L, false, 1L);

        assertFalse(res.active());
        assertFalse(doctor.getActive());
        assertNotNull(res.doctorProfile());
        assertFalse(res.doctorProfile().active());
    }

    @Test
    void updateUserStatus_selfDeactivation_throwsBadRequest() {
        User admin = buildUser(1L, "Shubham Kumar", "admin@medidesk.test", Role.ADMIN, true);
        when(userRepository.findById(1L)).thenReturn(Optional.of(admin));

        assertThrows(BadRequestException.class, () -> adminUserService.updateUserStatus(1L, false, 1L));
        verify(userRepository, never()).save(any());
    }

    @Test
    void updateUserStatus_missingUser_throwsResourceNotFound() {
        when(userRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> adminUserService.updateUserStatus(999L, false, 1L));
    }

    private User buildUser(Long id, String fullName, String email, Role role, boolean active) {
        User user = new User();
        user.setId(id);
        user.setFullName(fullName);
        user.setEmail(email);
        user.setPhone("9800000001");
        user.setRole(role);
        user.setActive(active);
        user.setCreatedAt(LocalDateTime.of(2026, 12, 1, 9, 0));
        return user;
    }
}
