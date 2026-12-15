package com.medidesk.auth.service;

import com.medidesk.auth.dto.request.LoginRequest;
import com.medidesk.auth.dto.request.RegisterRequest;
import com.medidesk.auth.dto.response.AuthResponse;
import com.medidesk.auth.dto.response.UserProfileResponse;
import com.medidesk.auth.entity.Patient;
import com.medidesk.auth.entity.User;
import com.medidesk.auth.exception.DuplicateResourceException;
import com.medidesk.auth.exception.InvalidCredentialsException;
import com.medidesk.auth.repository.PatientRepository;
import com.medidesk.auth.repository.UserRepository;
import com.medidesk.common.enums.Role;
import com.medidesk.common.security.JwtUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PatientRepository patientRepository;
    private final UserService userService;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final long jwtExpirationMs;

    public AuthService(UserRepository userRepository,
                       PatientRepository patientRepository,
                       UserService userService,
                       PasswordEncoder passwordEncoder,
                       JwtUtil jwtUtil,
                       @Value("${jwt.expiration-ms}") long jwtExpirationMs) {
        this.userRepository = userRepository;
        this.patientRepository = patientRepository;
        this.userService = userService;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
        this.jwtExpirationMs = jwtExpirationMs;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new DuplicateResourceException("Email is already registered");
        }

        User user = new User();
        user.setFullName(request.fullName().trim());
        user.setEmail(normalizedEmail);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setPhone(trimToNull(request.phone()));
        user.setRole(Role.PATIENT);
        user.setActive(true);
        User savedUser = userRepository.save(user);

        Patient patient = new Patient();
        patient.setUser(savedUser);
        patient.setDateOfBirth(request.dateOfBirth());
        patient.setGender(request.gender());
        patient.setEmergencyContact(trimToNull(request.emergencyContact()));
        Patient savedPatient = patientRepository.save(patient);

        String token = jwtUtil.generateToken(savedUser.getId(), savedUser.getEmail(), savedUser.getRole().name());
        UserProfileResponse profile = userService.toProfileResponse(savedUser, savedPatient, null);
        return AuthResponse.bearer(token, jwtExpirationMs, profile);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        User user = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> new InvalidCredentialsException("Invalid email or password"));

        if (!Boolean.TRUE.equals(user.getActive())) {
            throw new InvalidCredentialsException("Account is deactivated");
        }

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new InvalidCredentialsException("Invalid email or password");
        }

        String token = jwtUtil.generateToken(user.getId(), user.getEmail(), user.getRole().name());
        UserProfileResponse profile = userService.getCurrentUserProfile(user.getId());
        return AuthResponse.bearer(token, jwtExpirationMs, profile);
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
