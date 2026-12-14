package com.medidesk.notification.client;

import com.medidesk.notification.exception.ResourceNotFoundException;
import com.medidesk.notification.exception.ServiceUnavailableException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class BillingPdfGateway {

    private static final Logger log = LoggerFactory.getLogger(BillingPdfGateway.class);

    private final BillingServiceClient billingServiceClient;

    public BillingPdfGateway(BillingServiceClient billingServiceClient) {
        this.billingServiceClient = billingServiceClient;
    }

    @Retry(name = "billingService")
    @CircuitBreaker(name = "billingService", fallbackMethod = "fallbackGetInvoicePdf")
    public byte[] getInvoicePdf(Long invoiceId) {
        return billingServiceClient.getInvoicePdf(invoiceId);
    }

    @SuppressWarnings("unused")
    private byte[] fallbackGetInvoicePdf(Long invoiceId, Throwable ex) {
        if (ex instanceof ResourceNotFoundException rnf) {
            throw rnf;
        }
        log.warn("Billing service PDF call failed for invoiceId={}: {}", invoiceId, ex.getMessage());
        throw new ServiceUnavailableException("Billing service is temporarily unavailable", ex);
    }
}
