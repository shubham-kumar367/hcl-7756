package com.medidesk.auth.service;

import com.medidesk.auth.dto.request.CreateReceptionistRequest;
import com.medidesk.auth.dto.request.UpdateReceptionistRequest;
import com.medidesk.auth.dto.response.ReceptionistResponse;
import com.medidesk.auth.entity.User;
import com.medidesk.auth.exception.DuplicateResourceException;
import com.medidesk.auth.exception.ResourceNotFoundException;
import com.medidesk.auth.repository.UserRepository;
import com.medidesk.common.enums.Role;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReceptionistService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public ReceptionistService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public Page<ReceptionistResponse> listReceptionists(String query, Pageable pageable) {
        String normalizedQuery = trimToNull(query);
        return userRepository.searchByRole(Role.RECEPTIONIST, normalizedQuery, pageable)
                .map(this::toResponse);
    }

    @Transactional
    public ReceptionistResponse createReceptionist(CreateReceptionistRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new DuplicateResourceException("Email is already registered");
        }

        User user = new User();
        user.setFullName(request.fullName().trim());
        user.setEmail(normalizedEmail);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setPhone(trimToNull(request.phone()));
        user.setRole(Role.RECEPTIONIST);
        user.setActive(true);

        User saved = userRepository.save(user);
        return toResponse(saved);
    }

    @Transactional
    public ReceptionistResponse updateReceptionist(Long id, UpdateReceptionistRequest request) {
        User user = userRepository.findById(id)
                .filter(u -> u.getRole() == Role.RECEPTIONIST)
                .orElseThrow(() -> new ResourceNotFoundException("Receptionist not found with id: " + id));

        if (request.fullName() != null && !request.fullName().isBlank()) {
            user.setFullName(request.fullName().trim());
        }
        if (request.phone() != null) {
            user.setPhone(trimToNull(request.phone()));
        }
        if (request.active() != null) {
            user.setActive(request.active());
        }

        User updated = userRepository.save(user);
        return toResponse(updated);
    }

    private ReceptionistResponse toResponse(User user) {
        return new ReceptionistResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getPhone(),
                Boolean.TRUE.equals(user.getActive()),
                user.getCreatedAt()
        );
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
