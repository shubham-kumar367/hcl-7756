package com.medidesk.auth.service;

import com.medidesk.auth.dto.request.CreateDoctorRequest;
import com.medidesk.auth.dto.request.UpdateDoctorRequest;
import com.medidesk.auth.dto.response.DoctorResponse;
import com.medidesk.auth.dto.response.InternalDoctorResponse;
import com.medidesk.auth.entity.Doctor;
import com.medidesk.auth.entity.User;
import com.medidesk.auth.exception.DuplicateResourceException;
import com.medidesk.auth.repository.DoctorRepository;
import com.medidesk.auth.repository.UserRepository;
import com.medidesk.common.enums.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DoctorServiceTest {

    @Mock
    private DoctorRepository doctorRepository;
    @Mock
    private UserRepository userRepository;

    private DoctorService doctorService;

    @BeforeEach
    void setUp() {
        doctorService = new DoctorService(doctorRepository, userRepository, new BCryptPasswordEncoder());
    }

    @Test
    void createDoctor_validRequest_savesUserAndDoctor() {
        CreateDoctorRequest request = new CreateDoctorRequest(
                "Dr. Meera Iyer",
                "dr.iyer@medidesk.test",
                "Doctor@123",
                "9800011122",
                "Cardiology",
                "MBBS, DM",
                10,
                new BigDecimal("800.00")
        );

        when(userRepository.existsByEmailIgnoreCase("dr.iyer@medidesk.test")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(3L);
            return u;
        });
        when(doctorRepository.save(any(Doctor.class))).thenAnswer(inv -> {
            Doctor d = inv.getArgument(0);
            d.setId(7L);
            return d;
        });

        DoctorResponse response = doctorService.createDoctor(request);

        assertEquals(7L, response.id());
        assertEquals(3L, response.userId());
        assertEquals("Cardiology", response.specialization());
        assertEquals(new BigDecimal("800.00"), response.consultationFee());
        assertTrue(response.active());
    }

    @Test
    void createDoctor_duplicateEmail_throwsConflict() {
        CreateDoctorRequest request = new CreateDoctorRequest(
                "Dr. Meera Iyer", "dr.iyer@medidesk.test", "Doctor@123",
                null, "Cardiology", null, 5, new BigDecimal("500.00")
        );
        when(userRepository.existsByEmailIgnoreCase("dr.iyer@medidesk.test")).thenReturn(true);

        assertThrows(DuplicateResourceException.class, () -> doctorService.createDoctor(request));
        verify(doctorRepository, never()).save(any());
    }

    @Test
    void updateDoctor_updatesFeeAndActiveFlag() {
        User user = new User();
        user.setId(3L);
        user.setFullName("Dr. Meera Iyer");
        user.setEmail("dr.iyer@medidesk.test");
        user.setRole(Role.DOCTOR);
        user.setActive(true);

        Doctor doctor = new Doctor();
        doctor.setId(7L);
        doctor.setUser(user);
        doctor.setSpecialization("Cardiology");
        doctor.setConsultationFee(new BigDecimal("800.00"));
        doctor.setActive(true);

        when(doctorRepository.findWithUserById(7L)).thenReturn(Optional.of(doctor));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(doctorRepository.save(any(Doctor.class))).thenAnswer(inv -> inv.getArgument(0));

        DoctorResponse updated = doctorService.updateDoctor(7L, new UpdateDoctorRequest(
                null, null, null, null, null, new BigDecimal("950.00"), false
        ));

        assertEquals(new BigDecimal("950.00"), updated.consultationFee());
        assertFalse(updated.active());
        assertFalse(user.getActive());
    }

    @Test
    void getInternalDoctor_combinesUserAndDoctorActiveFlags() {
        User user = new User();
        user.setId(3L);
        user.setFullName("Dr. Meera Iyer");
        user.setActive(false);

        Doctor doctor = new Doctor();
        doctor.setId(7L);
        doctor.setUser(user);
        doctor.setSpecialization("Cardiology");
        doctor.setConsultationFee(new BigDecimal("800.00"));
        doctor.setActive(true);

        when(doctorRepository.findWithUserById(7L)).thenReturn(Optional.of(doctor));

        InternalDoctorResponse internal = doctorService.getInternalDoctor(7L);

        assertFalse(internal.active());
        assertEquals(new BigDecimal("800.00"), internal.consultationFee());
    }
}
