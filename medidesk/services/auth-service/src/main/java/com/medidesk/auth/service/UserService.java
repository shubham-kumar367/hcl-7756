package com.medidesk.auth.service;

import com.medidesk.auth.dto.response.UserProfileResponse;
import com.medidesk.auth.entity.Doctor;
import com.medidesk.auth.entity.Patient;
import com.medidesk.auth.entity.User;
import com.medidesk.auth.exception.ResourceNotFoundException;
import com.medidesk.auth.repository.DoctorRepository;
import com.medidesk.auth.repository.PatientRepository;
import com.medidesk.auth.repository.UserRepository;
import com.medidesk.common.enums.Role;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PatientRepository patientRepository;
    private final DoctorRepository doctorRepository;

    public UserService(UserRepository userRepository,
                       PatientRepository patientRepository,
                       DoctorRepository doctorRepository) {
        this.userRepository = userRepository;
        this.patientRepository = patientRepository;
        this.doctorRepository = doctorRepository;
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getCurrentUserProfile(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Patient patient = user.getRole() == Role.PATIENT
                ? patientRepository.findByUserId(userId).orElse(null)
                : null;
        Doctor doctor = user.getRole() == Role.DOCTOR
                ? doctorRepository.findByUserId(userId).orElse(null)
                : null;

        return toProfileResponse(user, patient, doctor);
    }

    public UserProfileResponse toProfileResponse(User user, Patient patient, Doctor doctor) {
        UserProfileResponse.PatientSummary patientSummary = patient == null ? null :
                new UserProfileResponse.PatientSummary(
                        patient.getId(),
                        patient.getDateOfBirth(),
                        patient.getGender(),
                        patient.getEmergencyContact()
                );

        UserProfileResponse.DoctorSummary doctorSummary = doctor == null ? null :
                new UserProfileResponse.DoctorSummary(
                        doctor.getId(),
                        doctor.getSpecialization(),
                        doctor.getQualification(),
                        doctor.getExperienceYears(),
                        doctor.getConsultationFee(),
                        Boolean.TRUE.equals(doctor.getActive())
                );

        return new UserProfileResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getPhone(),
                user.getRole(),
                Boolean.TRUE.equals(user.getActive()),
                user.getCreatedAt(),
                patientSummary,
                doctorSummary
        );
    }
}
