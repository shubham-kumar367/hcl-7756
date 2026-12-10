package com.medidesk.scheduling.client;

import com.medidesk.scheduling.exception.ResourceNotFoundException;
import com.medidesk.scheduling.exception.ServiceUnavailableException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class AuthDoctorGateway {

    private static final Logger log = LoggerFactory.getLogger(AuthDoctorGateway.class);

    private final AuthServiceClient authServiceClient;

    public AuthDoctorGateway(AuthServiceClient authServiceClient) {
        this.authServiceClient = authServiceClient;
    }

    @Retry(name = "authService")
    @CircuitBreaker(name = "authService", fallbackMethod = "fallbackGetDoctor")
    public AuthDoctorResponse getDoctor(Long doctorId) {
        return authServiceClient.getDoctor(doctorId);
    }

    @Retry(name = "authService")
    @CircuitBreaker(name = "authService", fallbackMethod = "fallbackGetDoctorByUserId")
    public AuthDoctorResponse getDoctorByUserId(Long userId) {
        return authServiceClient.getDoctorByUserId(userId);
    }

    @Retry(name = "authService")
    @CircuitBreaker(name = "authService", fallbackMethod = "fallbackGetPatient")
    public AuthPatientResponse getPatient(Long patientId) {
        return authServiceClient.getPatient(patientId);
    }

    @Retry(name = "authService")
    @CircuitBreaker(name = "authService", fallbackMethod = "fallbackGetPatientByUserId")
    public AuthPatientResponse getPatientByUserId(Long userId) {
        return authServiceClient.getPatientByUserId(userId);
    }

    @SuppressWarnings("unused")
    private AuthDoctorResponse fallbackGetDoctor(Long doctorId, Throwable ex) {
        return handleFailure("doctorId=" + doctorId, ex);
    }

    @SuppressWarnings("unused")
    private AuthDoctorResponse fallbackGetDoctorByUserId(Long userId, Throwable ex) {
        return handleFailure("doctorUserId=" + userId, ex);
    }

    @SuppressWarnings("unused")
    private AuthPatientResponse fallbackGetPatient(Long patientId, Throwable ex) {
        return handleFailure("patientId=" + patientId, ex);
    }

    @SuppressWarnings("unused")
    private AuthPatientResponse fallbackGetPatientByUserId(Long userId, Throwable ex) {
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
