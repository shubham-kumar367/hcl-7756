package com.medidesk.auth.service;

import com.medidesk.auth.dto.response.UserProfileResponse;
import com.medidesk.auth.entity.Doctor;
import com.medidesk.auth.entity.Patient;
import com.medidesk.auth.entity.User;
import com.medidesk.auth.exception.BadRequestException;
import com.medidesk.auth.exception.ResourceNotFoundException;
import com.medidesk.auth.repository.DoctorRepository;
import com.medidesk.auth.repository.PatientRepository;
import com.medidesk.auth.repository.UserRepository;
import com.medidesk.common.enums.Role;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class AdminUserService {

    private final UserRepository userRepository;
    private final PatientRepository patientRepository;
    private final DoctorRepository doctorRepository;
    private final UserService userService;

    public AdminUserService(UserRepository userRepository,
                            PatientRepository patientRepository,
                            DoctorRepository doctorRepository,
                            UserService userService) {
        this.userRepository = userRepository;
        this.patientRepository = patientRepository;
        this.doctorRepository = doctorRepository;
        this.userService = userService;
    }

    /**
     * Lists clinic users with optional role, active flag, and text query filters.
     */
    @Transactional(readOnly = true)
    public Page<UserProfileResponse> listUsers(Role role, Boolean active, String query, Pageable pageable) {
        Page<User> users = userRepository.searchUsers(role, active, trimToNull(query), pageable);

        List<Long> patientUserIds = users.getContent().stream()
                .filter(u -> u.getRole() == Role.PATIENT)
                .map(User::getId)
                .toList();
        Map<Long, Patient> patientsByUserId = patientUserIds.isEmpty()
                ? Map.of()
                : patientRepository.findByUserIdIn(patientUserIds).stream()
                        .collect(Collectors.toMap(p -> p.getUser().getId(), Function.identity()));

        List<Long> doctorUserIds = users.getContent().stream()
                .filter(u -> u.getRole() == Role.DOCTOR)
                .map(User::getId)
                .toList();
        Map<Long, Doctor> doctorsByUserId = doctorUserIds.isEmpty()
                ? Map.of()
                : doctorRepository.findByUserIdIn(doctorUserIds).stream()
                        .collect(Collectors.toMap(d -> d.getUser().getId(), Function.identity()));

        return users.map(u -> userService.toProfileResponse(
                u,
                patientsByUserId.get(u.getId()),
                doctorsByUserId.get(u.getId())
        ));
    }

    /**
     * Activates or deactivates a clinic user account while preventing self-deactivation.
     */
    @Transactional
    public UserProfileResponse updateUserStatus(Long userId, boolean active, Long actorUserId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

        if (!active && actorUserId != null && actorUserId.equals(user.getId())) {
            throw new BadRequestException("You cannot deactivate your own admin account");
        }

        user.setActive(active);
        User saved = userRepository.save(user);

        Patient patient = saved.getRole() == Role.PATIENT
                ? patientRepository.findByUserId(userId).orElse(null)
                : null;
        Doctor doctor = null;
        if (saved.getRole() == Role.DOCTOR) {
            doctor = doctorRepository.findByUserId(userId).orElse(null);
            if (doctor != null) {
                doctor.setActive(active);
                doctor = doctorRepository.save(doctor);
            }
        }

        return userService.toProfileResponse(saved, patient, doctor);
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
