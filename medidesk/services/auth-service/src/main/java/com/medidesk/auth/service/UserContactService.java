package com.medidesk.auth.service;

import com.medidesk.auth.dto.response.InternalContactResponse;
import com.medidesk.auth.entity.User;
import com.medidesk.auth.exception.ResourceNotFoundException;
import com.medidesk.auth.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserContactService {

    private final UserRepository userRepository;

    public UserContactService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public InternalContactResponse getUserContact(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));
        return new InternalContactResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                Boolean.TRUE.equals(user.getActive())
        );
    }
}
