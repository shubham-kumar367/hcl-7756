package com.medidesk.notification.client;

import com.medidesk.notification.exception.ResourceNotFoundException;
import com.medidesk.notification.exception.ServiceUnavailableException;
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

@SpringBootTest(classes = BillingPdfGatewayResilienceTest.TestConfig.class)
@TestPropertySource(properties = {
        "resilience4j.circuitbreaker.circuit-breaker-aspect-order=2147483644",
        "resilience4j.circuitbreaker.instances.billingService.sliding-window-size=4",
        "resilience4j.circuitbreaker.instances.billingService.minimum-number-of-calls=4",
        "resilience4j.circuitbreaker.instances.billingService.failure-rate-threshold=50",
        "resilience4j.circuitbreaker.instances.billingService.wait-duration-in-open-state=30s",
        "resilience4j.circuitbreaker.instances.billingService.ignore-exceptions=com.medidesk.notification.exception.ResourceNotFoundException",
        "resilience4j.retry.retry-aspect-order=2147483645",
        "resilience4j.retry.instances.billingService.max-attempts=2",
        "resilience4j.retry.instances.billingService.wait-duration=10ms",
        "resilience4j.retry.instances.billingService.ignore-exceptions=com.medidesk.notification.exception.ResourceNotFoundException"
})
class BillingPdfGatewayResilienceTest {

    @Configuration
    @ImportAutoConfiguration({
            AopAutoConfiguration.class,
            io.github.resilience4j.springboot3.circuitbreaker.autoconfigure.CircuitBreakerAutoConfiguration.class,
            io.github.resilience4j.springboot3.retry.autoconfigure.RetryAutoConfiguration.class
    })
    @Import(BillingPdfGateway.class)
    static class TestConfig {
    }

    @Autowired
    private BillingPdfGateway billingPdfGateway;

    @Autowired
    private CircuitBreakerRegistry circuitBreakerRegistry;

    @MockitoBean
    private BillingServiceClient billingServiceClient;

    @BeforeEach
    void resetCircuitBreaker() {
        circuitBreakerRegistry.circuitBreaker("billingService").reset();
    }

    @Test
    void whenBillingFailsRepeatedly_retriesFallbackThrowsServiceUnavailableAndOpensCircuit() {
        when(billingServiceClient.getInvoicePdf(1L)).thenThrow(new RuntimeException("Connection refused"));

        for (int i = 0; i < 4; i++) {
            assertThrows(ServiceUnavailableException.class, () -> billingPdfGateway.getInvoicePdf(1L));
        }

        CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker("billingService");
        assertEquals(CircuitBreaker.State.OPEN, cb.getState());
        verify(billingServiceClient, times(8)).getInvoicePdf(1L);
    }

    @Test
    void whenInvoiceNotFound_rethrowsResourceNotFoundWithoutRetryingOrOpeningCircuit() {
        when(billingServiceClient.getInvoicePdf(999L))
                .thenThrow(new ResourceNotFoundException("Invoice not found"));

        assertThrows(ResourceNotFoundException.class, () -> billingPdfGateway.getInvoicePdf(999L));

        CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker("billingService");
        assertEquals(CircuitBreaker.State.CLOSED, cb.getState());
        verify(billingServiceClient, times(1)).getInvoicePdf(999L);
    }
}
