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

    @SuppressWarnings("unused")
    private AuthDoctorResponse fallbackGetDoctor(Long doctorId, Throwable ex) {
        if (ex instanceof ResourceNotFoundException rnf) {
            throw rnf;
        }
        log.warn("Auth service call failed for doctorId={}: {}", doctorId, ex.getMessage());
        throw new ServiceUnavailableException("Auth service is temporarily unavailable; please try again shortly", ex);
    }
}
