package com.medidesk.auth.service;

import com.medidesk.auth.dto.request.CreateDoctorRequest;
import com.medidesk.auth.dto.request.UpdateDoctorRequest;
import com.medidesk.auth.dto.response.DoctorResponse;
import com.medidesk.auth.dto.response.InternalDoctorResponse;
import com.medidesk.auth.entity.Doctor;
import com.medidesk.auth.entity.User;
import com.medidesk.auth.exception.DuplicateResourceException;
import com.medidesk.auth.exception.ResourceNotFoundException;
import com.medidesk.auth.repository.DoctorRepository;
import com.medidesk.auth.repository.UserRepository;
import com.medidesk.common.enums.Role;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DoctorService {

    private final DoctorRepository doctorRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public DoctorService(DoctorRepository doctorRepository,
                         UserRepository userRepository,
                         PasswordEncoder passwordEncoder) {
        this.doctorRepository = doctorRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public Page<DoctorResponse> searchDoctors(String specialization, boolean activeOnly, Pageable pageable) {
        return doctorRepository.searchDoctors(specialization, activeOnly, pageable)
                .map(this::toDoctorResponse);
    }

    @Transactional(readOnly = true)
    public DoctorResponse getDoctorById(Long id) {
        Doctor doctor = doctorRepository.findWithUserById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found with id: " + id));
        return toDoctorResponse(doctor);
    }

    @Transactional(readOnly = true)
    public InternalDoctorResponse getInternalDoctor(Long id) {
        Doctor doctor = doctorRepository.findWithUserById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found with id: " + id));
        return toInternalDoctorResponse(doctor);
    }

    @Transactional(readOnly = true)
    public InternalDoctorResponse getInternalDoctorByUserId(Long userId) {
        Doctor doctor = doctorRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor profile not found for userId: " + userId));
        return toInternalDoctorResponse(doctor);
    }

    private InternalDoctorResponse toInternalDoctorResponse(Doctor doctor) {
        boolean active = Boolean.TRUE.equals(doctor.getActive())
                && Boolean.TRUE.equals(doctor.getUser().getActive());
        return new InternalDoctorResponse(
                doctor.getId(),
                doctor.getUser().getId(),
                doctor.getUser().getFullName(),
                doctor.getSpecialization(),
                doctor.getConsultationFee(),
                active
        );
    }

    @Transactional
    public DoctorResponse createDoctor(CreateDoctorRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new DuplicateResourceException("Email is already registered");
        }

        User user = new User();
        user.setFullName(request.fullName().trim());
        user.setEmail(normalizedEmail);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setPhone(trimToNull(request.phone()));
        user.setRole(Role.DOCTOR);
        user.setActive(true);
        User savedUser = userRepository.save(user);

        Doctor doctor = new Doctor();
        doctor.setUser(savedUser);
        doctor.setSpecialization(request.specialization().trim());
        doctor.setQualification(trimToNull(request.qualification()));
        doctor.setExperienceYears(request.experienceYears());
        doctor.setConsultationFee(request.consultationFee());
        doctor.setActive(true);
        Doctor savedDoctor = doctorRepository.save(doctor);

        return toDoctorResponse(savedDoctor);
    }

    @Transactional
    public DoctorResponse updateDoctor(Long id, UpdateDoctorRequest request) {
        Doctor doctor = doctorRepository.findWithUserById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found with id: " + id));
        User user = doctor.getUser();

        if (request.fullName() != null && !request.fullName().isBlank()) {
            user.setFullName(request.fullName().trim());
        }
        if (request.phone() != null) {
            user.setPhone(trimToNull(request.phone()));
        }
        if (request.specialization() != null && !request.specialization().isBlank()) {
            doctor.setSpecialization(request.specialization().trim());
        }
        if (request.qualification() != null) {
            doctor.setQualification(trimToNull(request.qualification()));
        }
        if (request.experienceYears() != null) {
            doctor.setExperienceYears(request.experienceYears());
        }
        if (request.consultationFee() != null) {
            doctor.setConsultationFee(request.consultationFee());
        }
        if (request.active() != null) {
            doctor.setActive(request.active());
            user.setActive(request.active());
        }

        userRepository.save(user);
        Doctor updated = doctorRepository.save(doctor);
        return toDoctorResponse(updated);
    }

    private DoctorResponse toDoctorResponse(Doctor doctor) {
        User user = doctor.getUser();
        return new DoctorResponse(
                doctor.getId(),
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getPhone(),
                doctor.getSpecialization(),
                doctor.getQualification(),
                doctor.getExperienceYears(),
                doctor.getConsultationFee(),
                Boolean.TRUE.equals(doctor.getActive()) && Boolean.TRUE.equals(user.getActive())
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
