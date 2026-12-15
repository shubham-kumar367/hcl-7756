package com.medidesk.billing.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "auth-service", url = "${medidesk.services.auth-url}")
public interface AuthServiceClient {

    @GetMapping("/internal/doctors/by-user/{userId}")
    AuthDoctorResponse getDoctorByUserId(@PathVariable("userId") Long userId);

    @GetMapping("/internal/patients/by-user/{userId}")
    AuthPatientResponse getPatientByUserId(@PathVariable("userId") Long userId);
}
