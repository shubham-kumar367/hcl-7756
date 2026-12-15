package com.medidesk.auth.service;

import com.medidesk.auth.dto.request.LoginRequest;
import com.medidesk.auth.dto.request.RegisterRequest;
import com.medidesk.auth.dto.response.AuthResponse;
import com.medidesk.auth.dto.response.UserProfileResponse;
import com.medidesk.auth.entity.Patient;
import com.medidesk.auth.entity.User;
import com.medidesk.auth.enums.Gender;
import com.medidesk.auth.exception.DuplicateResourceException;
import com.medidesk.auth.exception.InvalidCredentialsException;
import com.medidesk.auth.repository.PatientRepository;
import com.medidesk.auth.repository.UserRepository;
import com.medidesk.common.enums.Role;
import com.medidesk.common.security.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PatientRepository patientRepository;
    @Mock
    private UserService userService;

    private PasswordEncoder passwordEncoder;
    private JwtUtil jwtUtil;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        jwtUtil = new JwtUtil("medidesk-test-jwt-secret-key-at-least-32-characters", 3600000L);
        authService = new AuthService(userRepository, patientRepository, userService, passwordEncoder, jwtUtil, 3600000L);
    }

    @Test
    void register_validPatient_createsUserAndReturnsJwt() {
        RegisterRequest request = new RegisterRequest(
                "Rohan Verma",
                "rohan@medidesk.test",
                "Password@123",
                "9876543210",
                LocalDate.of(1998, 3, 10),
                Gender.MALE,
                "9876543211"
        );

        when(userRepository.existsByEmailIgnoreCase("rohan@medidesk.test")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(10L);
            u.setCreatedAt(LocalDateTime.now());
            return u;
        });
        when(patientRepository.save(any(Patient.class))).thenAnswer(inv -> {
            Patient p = inv.getArgument(0);
            p.setId(20L);
            return p;
        });
        when(userService.toProfileResponse(any(), any(), isNull())).thenReturn(
                new UserProfileResponse(10L, "Rohan Verma", "rohan@medidesk.test", "9876543210",
                        Role.PATIENT, true, LocalDateTime.now(),
                        new UserProfileResponse.PatientSummary(20L, LocalDate.of(1998, 3, 10), Gender.MALE, "9876543211"),
                        null)
        );

        AuthResponse response = authService.register(request);

        assertEquals("Bearer", response.tokenType());
        assertTrue(jwtUtil.isTokenValid(response.accessToken()));
        assertEquals(10L, jwtUtil.extractUserId(response.accessToken()));
        assertEquals("PATIENT", jwtUtil.extractRole(response.accessToken()));
        verify(patientRepository).save(any(Patient.class));
    }

    @Test
    void register_duplicateEmail_throwsConflict() {
        RegisterRequest request = new RegisterRequest(
                "Rohan Verma", "dup@medidesk.test", "Password@123",
                null, LocalDate.of(1998, 3, 10), Gender.MALE, null
        );
        when(userRepository.existsByEmailIgnoreCase("dup@medidesk.test")).thenReturn(true);

        assertThrows(DuplicateResourceException.class, () -> authService.register(request));
        verify(userRepository, never()).save(any());
    }

    @Test
    void login_validCredentials_returnsToken() {
        User user = new User();
        user.setId(5L);
        user.setEmail("admin@medidesk.test");
        user.setPasswordHash(passwordEncoder.encode("Secret@123"));
        user.setRole(Role.ADMIN);
        user.setActive(true);

        when(userRepository.findByEmailIgnoreCase("admin@medidesk.test")).thenReturn(Optional.of(user));
        when(userService.getCurrentUserProfile(5L)).thenReturn(
                new UserProfileResponse(5L, "Admin", "admin@medidesk.test", null, Role.ADMIN, true, LocalDateTime.now(), null, null)
        );

        AuthResponse response = authService.login(new LoginRequest("admin@medidesk.test", "Secret@123"));

        assertTrue(jwtUtil.isTokenValid(response.accessToken()));
        assertEquals("ADMIN", jwtUtil.extractRole(response.accessToken()));
    }

    @Test
    void login_wrongPassword_throwsInvalidCredentials() {
        User user = new User();
        user.setId(5L);
        user.setEmail("admin@medidesk.test");
        user.setPasswordHash(passwordEncoder.encode("Secret@123"));
        user.setRole(Role.ADMIN);
        user.setActive(true);

        when(userRepository.findByEmailIgnoreCase("admin@medidesk.test")).thenReturn(Optional.of(user));

        assertThrows(InvalidCredentialsException.class,
                () -> authService.login(new LoginRequest("admin@medidesk.test", "WrongPass")));
    }

    @Test
    void login_inactiveUser_throwsInvalidCredentials() {
        User user = new User();
        user.setId(6L);
        user.setEmail("inactive@medidesk.test");
        user.setPasswordHash(passwordEncoder.encode("Secret@123"));
        user.setRole(Role.PATIENT);
        user.setActive(false);

        when(userRepository.findByEmailIgnoreCase("inactive@medidesk.test")).thenReturn(Optional.of(user));

        assertThrows(InvalidCredentialsException.class,
                () -> authService.login(new LoginRequest("inactive@medidesk.test", "Secret@123")));
    }
}
