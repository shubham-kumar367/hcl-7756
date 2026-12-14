package com.medidesk.notification.client;

import com.medidesk.notification.exception.ResourceNotFoundException;
import com.medidesk.notification.exception.ServiceUnavailableException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class AuthPatientGateway {

    private static final Logger log = LoggerFactory.getLogger(AuthPatientGateway.class);

    private final AuthServiceClient authServiceClient;

    public AuthPatientGateway(AuthServiceClient authServiceClient) {
        this.authServiceClient = authServiceClient;
    }

    @Retry(name = "authService")
    @CircuitBreaker(name = "authService", fallbackMethod = "fallbackGetPatient")
    public AuthPatientResponse getPatient(Long patientId) {
        return authServiceClient.getPatient(patientId);
    }

    @Retry(name = "authService")
    @CircuitBreaker(name = "authService", fallbackMethod = "fallbackGetUserContact")
    public AuthContactResponse getUserContact(Long userId) {
        return authServiceClient.getUserContact(userId);
    }

    @SuppressWarnings("unused")
    private AuthPatientResponse fallbackGetPatient(Long patientId, Throwable ex) {
        return handleFailure("patientId=" + patientId, ex);
    }

    @SuppressWarnings("unused")
    private AuthContactResponse fallbackGetUserContact(Long userId, Throwable ex) {
        return handleFailure("userId=" + userId, ex);
    }

    private <T> T handleFailure(String target, Throwable ex) {
        if (ex instanceof ResourceNotFoundException rnf) {
            throw rnf;
        }
        log.warn("Auth service call failed for {}: {}", target, ex.getMessage());
        throw new ServiceUnavailableException("Auth service is temporarily unavailable", ex);
    }
}
