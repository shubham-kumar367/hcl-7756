package com.medidesk.auth.config;

import com.medidesk.auth.entity.User;
import com.medidesk.auth.repository.DoctorRepository;
import com.medidesk.auth.repository.PatientRepository;
import com.medidesk.auth.repository.UserRepository;
import com.medidesk.common.enums.Role;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DemoDataSeederTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PatientRepository patientRepository;
    @Mock
    private DoctorRepository doctorRepository;
    @Mock
    private PasswordEncoder passwordEncoder;

    @Test
    void run_emptyDatabase_seedsAdminAsShubhamKumar() {
        when(userRepository.count()).thenReturn(0L);
        when(passwordEncoder.encode("MediDesk@123")).thenReturn("hashed-pass");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        DemoDataSeeder seeder = new DemoDataSeeder(
                userRepository, patientRepository, doctorRepository, passwordEncoder, "MediDesk@123"
        );
        seeder.run();

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository, times(6)).save(userCaptor.capture());

        User admin = userCaptor.getAllValues().stream()
                .filter(u -> u.getRole() == Role.ADMIN)
                .findFirst()
                .orElseThrow();

        assertThat(admin.getFullName()).isEqualTo("Shubham Kumar");
        assertThat(admin.getEmail()).isEqualTo("admin@medidesk.local");
        assertThat(admin.getRole()).isEqualTo(Role.ADMIN);
    }
}
