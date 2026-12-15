package com.medidesk.billing.dto.response;

public record InvoicePdfFile(String invoiceNo, byte[] content) {
}
