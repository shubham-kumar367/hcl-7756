package com.medidesk.notification.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "auth-service", url = "${medidesk.services.auth-url}")
public interface AuthServiceClient {

    @GetMapping("/internal/patients/{id}")
    AuthPatientResponse getPatient(@PathVariable("id") Long id);

    @GetMapping("/internal/users/{userId}/contact")
    AuthContactResponse getUserContact(@PathVariable("userId") Long userId);
}
