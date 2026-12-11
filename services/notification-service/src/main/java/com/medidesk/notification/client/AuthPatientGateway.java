package com.medidesk.notification.client;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.springframework.stereotype.Component;

@Component
public class AuthPatientGateway {

    private final AuthServiceClient authServiceClient;

    public AuthPatientGateway(AuthServiceClient authServiceClient) {
        this.authServiceClient = authServiceClient;
    }

    @Retry(name = "authService")
    @CircuitBreaker(name = "authService")
    public AuthPatientResponse getPatient(Long patientId) {
        return authServiceClient.getPatient(patientId);
    }
}
