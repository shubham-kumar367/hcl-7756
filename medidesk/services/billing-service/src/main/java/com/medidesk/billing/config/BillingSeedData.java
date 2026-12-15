package com.medidesk.billing.config;

import com.medidesk.billing.entity.Invoice;
import com.medidesk.billing.entity.Payment;
import com.medidesk.billing.enums.InvoiceStatus;
import com.medidesk.billing.enums.PaymentMethod;
import com.medidesk.billing.repository.InvoiceRepository;
import com.medidesk.billing.repository.PaymentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Seeds one sample PAID invoice matching the seeded completed appointment so dashboards have initial data.
 */
@Component
@ConditionalOnProperty(name = "medidesk.billing.seed-enabled", havingValue = "true")
public class BillingSeedData implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(BillingSeedData.class);

    private final InvoiceRepository invoiceRepository;
    private final PaymentRepository paymentRepository;

    public BillingSeedData(InvoiceRepository invoiceRepository, PaymentRepository paymentRepository) {
        this.invoiceRepository = invoiceRepository;
        this.paymentRepository = paymentRepository;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (invoiceRepository.count() > 0) {
            return;
        }

        Invoice invoice = new Invoice();
        invoice.setInvoiceNo("INV-SEED-0001");
        invoice.setAppointmentId(1L);
        invoice.setPatientId(1L);
        invoice.setDoctorId(1L);
        invoice.setPatientName("Rohan Verma");
        invoice.setDoctorName("Dr. Vikram Sharma");
        invoice.setSpecialization("General Medicine");
        invoice.setAppointmentNo("APT-SEED-0001");
        invoice.setSlotStart(LocalDate.now().atTime(9, 0));
        invoice.setConsultationFee(new BigDecimal("500.00"));
        invoice.setDiscountAmount(new BigDecimal("0.00"));
        invoice.setTaxAmount(new BigDecimal("25.00"));
        invoice.setTotalAmount(new BigDecimal("525.00"));
        invoice.setStatus(InvoiceStatus.PAID);
        Invoice saved = invoiceRepository.save(invoice);

        Payment payment = new Payment();
        payment.setInvoice(saved);
        payment.setAmount(new BigDecimal("525.00"));
        payment.setMethod(PaymentMethod.UPI);
        payment.setTransactionRef("UPI-SEED-1001");
        payment.setReceivedBy(2L);
        paymentRepository.save(payment);

        log.info("Seeded sample invoice INV-SEED-0001 in billing_db");
    }
}
