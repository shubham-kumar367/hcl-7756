package com.medidesk.auth.config;

import com.medidesk.auth.entity.Doctor;
import com.medidesk.auth.entity.Patient;
import com.medidesk.auth.entity.User;
import com.medidesk.auth.enums.Gender;
import com.medidesk.auth.repository.DoctorRepository;
import com.medidesk.auth.repository.PatientRepository;
import com.medidesk.auth.repository.UserRepository;
import com.medidesk.common.enums.Role;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Seeds fictional demo accounts on first startup for local testing and demonstrations.
 */
@Component
@ConditionalOnProperty(name = "medidesk.seed.enabled", havingValue = "true")
public class DemoDataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private final UserRepository userRepository;
    private final PatientRepository patientRepository;
    private final DoctorRepository doctorRepository;
    private final PasswordEncoder passwordEncoder;
    private final String demoPassword;

    public DemoDataSeeder(UserRepository userRepository,
                          PatientRepository patientRepository,
                          DoctorRepository doctorRepository,
                          PasswordEncoder passwordEncoder,
                          @Value("${medidesk.seed.demo-password}") String demoPassword) {
        this.userRepository = userRepository;
        this.patientRepository = patientRepository;
        this.doctorRepository = doctorRepository;
        this.passwordEncoder = passwordEncoder;
        this.demoPassword = demoPassword;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (userRepository.count() > 0) {
            return;
        }

        String encoded = passwordEncoder.encode(demoPassword);

        saveUser("Shubham Kumar", "admin@medidesk.local", "9800000001", Role.ADMIN, encoded);
        saveUser("Priya Nair", "reception@medidesk.local", "9800000002", Role.RECEPTIONIST, encoded);

        User doc1User = saveUser("Dr. Vikram Sharma", "dr.sharma@medidesk.local", "9800000003", Role.DOCTOR, encoded);
        saveDoctor(doc1User, "General Medicine", "MBBS, MD", 12, new BigDecimal("500.00"));

        User doc2User = saveUser("Dr. Ananya Kapoor", "dr.kapoor@medidesk.local", "9800000004", Role.DOCTOR, encoded);
        saveDoctor(doc2User, "Pediatrics", "MBBS, DCH", 8, new BigDecimal("650.00"));

        User patientUser = saveUser("Rohan Verma", "patient@medidesk.local", "9800000005", Role.PATIENT, encoded);
        savePatient(patientUser, LocalDate.of(1996, 5, 14), Gender.MALE, "9800000099");

        User patient2User = saveUser("Neha Joshi", "patient2@medidesk.local", "9800000006", Role.PATIENT, encoded);
        savePatient(patient2User, LocalDate.of(1994, 11, 22), Gender.FEMALE, "9800000088");

        log.info("Seeded fictional MediDesk demo users in auth_db");
    }

    private void savePatient(User user, LocalDate dob, Gender gender, String emergencyContact) {
        Patient patient = new Patient();
        patient.setUser(user);
        patient.setDateOfBirth(dob);
        patient.setGender(gender);
        patient.setEmergencyContact(emergencyContact);
        patientRepository.save(patient);
    }

    private User saveUser(String fullName, String email, String phone, Role role, String encodedPassword) {
        User user = new User();
        user.setFullName(fullName);
        user.setEmail(email);
        user.setPhone(phone);
        user.setRole(role);
        user.setPasswordHash(encodedPassword);
        user.setActive(true);
        return userRepository.save(user);
    }

    private void saveDoctor(User user, String specialization, String qualification, int experienceYears, BigDecimal fee) {
        Doctor doctor = new Doctor();
        doctor.setUser(user);
        doctor.setSpecialization(specialization);
        doctor.setQualification(qualification);
        doctor.setExperienceYears(experienceYears);
        doctor.setConsultationFee(fee);
        doctor.setActive(true);
        doctorRepository.save(doctor);
    }
}
