package com.medidesk.auth.controller;

import com.medidesk.auth.dto.response.InternalContactResponse;
import com.medidesk.auth.service.UserContactService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/users")
public class InternalUserController {

    private final UserContactService userContactService;

    public InternalUserController(UserContactService userContactService) {
        this.userContactService = userContactService;
    }

    @GetMapping("/{userId}/contact")
    public ResponseEntity<InternalContactResponse> getUserContact(@PathVariable Long userId) {
        return ResponseEntity.ok(userContactService.getUserContact(userId));
    }
}
