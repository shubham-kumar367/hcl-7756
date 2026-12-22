package com.medidesk.auth.service;

import com.medidesk.auth.dto.request.CreateReceptionistRequest;
import com.medidesk.auth.dto.request.UpdateReceptionistRequest;
import com.medidesk.auth.dto.response.ReceptionistResponse;
import com.medidesk.auth.entity.User;
import com.medidesk.auth.exception.DuplicateResourceException;
import com.medidesk.auth.exception.ResourceNotFoundException;
import com.medidesk.auth.repository.UserRepository;
import com.medidesk.common.enums.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReceptionistServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    private ReceptionistService receptionistService;

    @BeforeEach
    void setUp() {
        receptionistService = new ReceptionistService(userRepository, passwordEncoder);
    }

    @Test
    void createReceptionist_validInput_normalizesEmailHashesPasswordAndSetsRole() {
        CreateReceptionistRequest req = new CreateReceptionistRequest(
                "  Kavita Rao ", "Kavita.Rao@MediDesk.Test ", "SecretPass@123", " 9811112222 "
        );
        when(userRepository.existsByEmailIgnoreCase("kavita.rao@medidesk.test")).thenReturn(false);
        when(passwordEncoder.encode("SecretPass@123")).thenReturn("$2a$10$hashed");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User saved = inv.getArgument(0);
            saved.setId(7L);
            saved.setCreatedAt(LocalDateTime.of(2026, 12, 22, 10, 0));
            return saved;
        });

        ReceptionistResponse res = receptionistService.createReceptionist(req);

        assertEquals(7L, res.id());
        assertEquals("Kavita Rao", res.fullName());
        assertEquals("kavita.rao@medidesk.test", res.email());
        assertEquals("9811112222", res.phone());
        assertTrue(res.active());

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertEquals(Role.RECEPTIONIST, captor.getValue().getRole());
        assertEquals("$2a$10$hashed", captor.getValue().getPasswordHash());
    }

    @Test
    void createReceptionist_duplicateEmail_throwsDuplicateResourceException() {
        CreateReceptionistRequest req = new CreateReceptionistRequest(
                "Kavita Rao", "reception@medidesk.test", "SecretPass@123", null
        );
        when(userRepository.existsByEmailIgnoreCase("reception@medidesk.test")).thenReturn(true);

        assertThrows(DuplicateResourceException.class, () -> receptionistService.createReceptionist(req));
        verify(userRepository, never()).save(any());
    }

    @Test
    void updateReceptionist_nonReceptionistUser_throwsResourceNotFound() {
        User patient = new User();
        patient.setId(9L);
        patient.setRole(Role.PATIENT);
        when(userRepository.findById(9L)).thenReturn(Optional.of(patient));

        assertThrows(ResourceNotFoundException.class,
                () -> receptionistService.updateReceptionist(9L, new UpdateReceptionistRequest("Name", null, false)));
    }

    @Test
    void listReceptionists_returnsPagedResponses() {
        User rec = new User();
        rec.setId(2L);
        rec.setFullName("Priya Nair");
        rec.setEmail("reception@medidesk.test");
        rec.setRole(Role.RECEPTIONIST);
        rec.setActive(true);
        rec.setCreatedAt(LocalDateTime.of(2026, 12, 1, 9, 0));

        when(userRepository.searchByRole(Role.RECEPTIONIST, "priya", PageRequest.of(0, 10)))
                .thenReturn(new PageImpl<>(List.of(rec)));

        var page = receptionistService.listReceptionists(" priya ", PageRequest.of(0, 10));
        assertEquals(1, page.getTotalElements());
        assertEquals("Priya Nair", page.getContent().get(0).fullName());
    }
}
