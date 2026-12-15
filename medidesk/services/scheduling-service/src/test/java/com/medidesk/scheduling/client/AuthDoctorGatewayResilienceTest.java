package com.medidesk.scheduling.client;

import com.medidesk.scheduling.exception.ResourceNotFoundException;
import com.medidesk.scheduling.exception.ServiceUnavailableException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.aop.AopAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(classes = AuthDoctorGatewayResilienceTest.TestConfig.class)
@TestPropertySource(properties = {
        "resilience4j.circuitbreaker.instances.authService.sliding-window-size=5",
        "resilience4j.circuitbreaker.instances.authService.minimum-number-of-calls=5",
        "resilience4j.circuitbreaker.instances.authService.failure-rate-threshold=50",
        "resilience4j.circuitbreaker.instances.authService.wait-duration-in-open-state=30s",
        "resilience4j.circuitbreaker.instances.authService.ignore-exceptions=com.medidesk.scheduling.exception.ResourceNotFoundException",
        "resilience4j.retry.instances.authService.max-attempts=1",
        "resilience4j.retry.instances.authService.ignore-exceptions=com.medidesk.scheduling.exception.ResourceNotFoundException"
})
class AuthDoctorGatewayResilienceTest {

    @Configuration
    @ImportAutoConfiguration({
            AopAutoConfiguration.class,
            io.github.resilience4j.springboot3.circuitbreaker.autoconfigure.CircuitBreakerAutoConfiguration.class,
            io.github.resilience4j.springboot3.retry.autoconfigure.RetryAutoConfiguration.class
    })
    @Import(AuthDoctorGateway.class)
    static class TestConfig {
    }

    @Autowired
    private AuthDoctorGateway authDoctorGateway;

    @Autowired
    private CircuitBreakerRegistry circuitBreakerRegistry;

    @MockitoBean
    private AuthServiceClient authServiceClient;

    @BeforeEach
    void resetCircuitBreaker() {
        circuitBreakerRegistry.circuitBreaker("authService").reset();
    }

    @Test
    void whenAuthServiceFailsRepeatedly_fallbackReturns503AndCircuitOpens() {
        when(authServiceClient.getDoctor(1L)).thenThrow(new RuntimeException("Connection refused"));

        for (int i = 0; i < 5; i++) {
            assertThrows(ServiceUnavailableException.class, () -> authDoctorGateway.getDoctor(1L));
        }

        CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker("authService");
        assertEquals(CircuitBreaker.State.OPEN, cb.getState());

        // Next call short-circuits immediately without invoking AuthServiceClient again
        assertThrows(ServiceUnavailableException.class, () -> authDoctorGateway.getDoctor(1L));
        verify(authServiceClient, times(5)).getDoctor(1L);
    }

    @Test
    void whenAuthServiceReturns404_rethrowsNotFoundWithoutTrippingCircuit() {
        when(authServiceClient.getDoctor(99L)).thenThrow(new ResourceNotFoundException("Doctor not found"));

        for (int i = 0; i < 6; i++) {
            assertThrows(ResourceNotFoundException.class, () -> authDoctorGateway.getDoctor(99L));
        }

        assertEquals(CircuitBreaker.State.CLOSED, circuitBreakerRegistry.circuitBreaker("authService").getState());
    }
}
