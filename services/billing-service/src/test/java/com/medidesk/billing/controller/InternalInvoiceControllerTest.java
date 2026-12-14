package com.medidesk.billing.controller;

import com.medidesk.billing.config.SecurityConfig;
import com.medidesk.billing.dto.response.InvoicePdfFile;
import com.medidesk.billing.exception.ResourceNotFoundException;
import com.medidesk.billing.service.InvoiceService;
import com.medidesk.common.constants.Headers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(InternalInvoiceController.class)
@Import(SecurityConfig.class)
class InternalInvoiceControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private InvoiceService invoiceService;

    @Test
    void getInternalPdf_withoutServiceToken_returns401() throws Exception {
        mockMvc.perform(get("/internal/invoices/1/pdf"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void getInternalPdf_withValidServiceToken_returns200Pdf() throws Exception {
        byte[] samplePdf = "%PDF-1.4\n".getBytes();
        when(invoiceService.generateInvoicePdfInternal(1L))
                .thenReturn(new InvoicePdfFile("INV-261214-0001", samplePdf));

        mockMvc.perform(get("/internal/invoices/1/pdf")
                        .header(Headers.INTERNAL_TOKEN_HEADER, "test-internal-token"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        containsString("invoice-INV-261214-0001.pdf")))
                .andExpect(content().bytes(samplePdf));
    }

    @Test
    void getInternalPdf_unknownInvoice_returns404() throws Exception {
        when(invoiceService.generateInvoicePdfInternal(999L))
                .thenThrow(new ResourceNotFoundException("Invoice not found with id: 999"));

        mockMvc.perform(get("/internal/invoices/999/pdf")
                        .header(Headers.INTERNAL_TOKEN_HEADER, "test-internal-token"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }
}
