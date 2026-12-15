package com.medidesk.billing.client;

import com.medidesk.billing.exception.ResourceNotFoundException;
import com.medidesk.billing.exception.ServiceUnavailableException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class AuthLookupGateway {

    private static final Logger log = LoggerFactory.getLogger(AuthLookupGateway.class);

    private final AuthServiceClient authServiceClient;

    public AuthLookupGateway(AuthServiceClient authServiceClient) {
        this.authServiceClient = authServiceClient;
    }

    @Retry(name = "authService")
    @CircuitBreaker(name = "authService", fallbackMethod = "fallbackDoctor")
    public AuthDoctorResponse getDoctorByUserId(Long userId) {
        return authServiceClient.getDoctorByUserId(userId);
    }

    @Retry(name = "authService")
    @CircuitBreaker(name = "authService", fallbackMethod = "fallbackPatient")
    public AuthPatientResponse getPatientByUserId(Long userId) {
        return authServiceClient.getPatientByUserId(userId);
    }

    @SuppressWarnings("unused")
    private AuthDoctorResponse fallbackDoctor(Long userId, Throwable ex) {
        return handleFailure("doctorUserId=" + userId, ex);
    }

    @SuppressWarnings("unused")
    private AuthPatientResponse fallbackPatient(Long userId, Throwable ex) {
        return handleFailure("patientUserId=" + userId, ex);
    }

    private <T> T handleFailure(String target, Throwable ex) {
        if (ex instanceof ResourceNotFoundException rnf) {
            throw rnf;
        }
        log.warn("Auth service call failed for {}: {}", target, ex.getMessage());
        throw new ServiceUnavailableException("Auth service is temporarily unavailable; please try again shortly", ex);
    }
}
