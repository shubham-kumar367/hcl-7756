package com.medidesk.billing.controller;

import com.medidesk.billing.dto.request.ApplyDiscountRequest;
import com.medidesk.billing.dto.request.RecordPaymentRequest;
import com.medidesk.billing.dto.response.InvoicePdfFile;
import com.medidesk.billing.dto.response.InvoiceResponse;
import com.medidesk.billing.enums.InvoiceStatus;
import com.medidesk.billing.security.AuthenticatedUser;
import com.medidesk.billing.service.InvoiceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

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

    @GetMapping(value = "/{id}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    @Operation(
            summary = "Download invoice as PDF",
            description = "Generates an A4 PDF copy of the invoice with patient/doctor snapshot and payment status."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "PDF generated"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid JWT"),
            @ApiResponse(responseCode = "403", description = "Access denied for this invoice"),
            @ApiResponse(responseCode = "404", description = "Invoice not found")
    })
    public ResponseEntity<byte[]> downloadInvoicePdf(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        InvoicePdfFile pdf = invoiceService.generateInvoicePdf(id, actor);
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename("invoice-" + pdf.invoiceNo() + ".pdf")
                .build();
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(pdf.content());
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

    @PostMapping("/{id}/resend-email")
    @PreAuthorize("hasAnyRole('RECEPTIONIST','ADMIN')")
    @Operation(
            summary = "Resend invoice email with PDF",
            description = "Queues another invoice email delivery for the patient (rate limited per invoice)."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "202", description = "Email resend queued"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid JWT"),
            @ApiResponse(responseCode = "403", description = "Only receptionist or admin can resend invoice emails"),
            @ApiResponse(responseCode = "404", description = "Invoice not found"),
            @ApiResponse(responseCode = "429", description = "Rate limit exceeded; retry after cooldown")
    })
    public ResponseEntity<Map<String, String>> resendInvoiceEmail(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        invoiceService.resendInvoiceEmail(id, actor);
        return ResponseEntity.accepted().body(Map.of("message", "Invoice email queued for delivery"));
    }
}
