package com.medidesk.notification.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "billing-service", url = "${medidesk.services.billing-url}")
public interface BillingServiceClient {

    @GetMapping(value = "/internal/invoices/{id}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    byte[] getInvoicePdf(@PathVariable("id") Long id);
}
