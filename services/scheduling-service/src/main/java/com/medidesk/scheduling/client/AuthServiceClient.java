package com.medidesk.scheduling.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "auth-service", url = "${medidesk.services.auth-url}")
public interface AuthServiceClient {

    @GetMapping("/internal/doctors/{id}")
    AuthDoctorResponse getDoctor(@PathVariable("id") Long id);
}
