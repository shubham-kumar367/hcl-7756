package com.medidesk.billing.controller;

import com.medidesk.billing.dto.request.ApplyDiscountRequest;
import com.medidesk.billing.dto.request.RecordPaymentRequest;
import com.medidesk.billing.dto.response.InvoiceResponse;
import com.medidesk.billing.enums.InvoiceStatus;
import com.medidesk.billing.security.AuthenticatedUser;
import com.medidesk.billing.service.InvoiceService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/invoices")
public class InvoiceController {

    private final InvoiceService invoiceService;

    public InvoiceController(InvoiceService invoiceService) {
        this.invoiceService = invoiceService;
    }

    @GetMapping
    public ResponseEntity<Page<InvoiceResponse>> listInvoices(
            @RequestParam(required = false) InvoiceStatus status,
            @PageableDefault(size = 10, sort = "issuedAt", direction = Sort.Direction.DESC) Pageable pageable,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.ok(invoiceService.listInvoices(status, pageable, actor));
    }

    @GetMapping("/{id}")
    public ResponseEntity<InvoiceResponse> getInvoice(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.ok(invoiceService.getInvoice(id, actor));
    }

    @PatchMapping("/{id}/discount")
    @PreAuthorize("hasAnyRole('RECEPTIONIST','ADMIN')")
    public ResponseEntity<InvoiceResponse> applyDiscount(
            @PathVariable Long id,
            @Valid @RequestBody ApplyDiscountRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.ok(invoiceService.applyDiscount(id, request, actor));
    }

    @PostMapping("/{id}/payments")
    @PreAuthorize("hasAnyRole('RECEPTIONIST','ADMIN')")
    public ResponseEntity<InvoiceResponse> recordPayment(
            @PathVariable Long id,
            @Valid @RequestBody RecordPaymentRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(invoiceService.recordPayment(id, request, actor));
    }
}
