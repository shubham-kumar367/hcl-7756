package com.medidesk.billing.service;

import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.medidesk.billing.entity.Invoice;
import com.medidesk.billing.entity.Payment;
import com.medidesk.billing.enums.InvoiceStatus;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Generates clean A4 PDF invoices using OpenPDF and snapshot data stored on the invoice.
 */
@Service
public class InvoicePdfService {

    private static final DateTimeFormatter DATE_TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final String NOT_AVAILABLE = "Not available";

    private static final Color TEAL = new Color(15, 118, 110);
    private static final Color DARK_TEXT = new Color(15, 23, 42);
    private static final Color MUTED_TEXT = new Color(71, 85, 105);
    private static final Color SURFACE_ALT = new Color(241, 245, 249);
    private static final Color BORDER_COLOR = new Color(203, 213, 225);
    private static final Color PAID_BG = new Color(220, 252, 231);
    private static final Color PAID_TEXT = new Color(21, 128, 61);
    private static final Color PENDING_BG = new Color(254, 243, 199);
    private static final Color PENDING_TEXT = new Color(180, 83, 9);

    public byte[] generatePdf(Invoice invoice, List<Payment> payments) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 40, 40, 40, 40);
        try {
            PdfWriter.getInstance(document, out);
            document.open();

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 20, TEAL);
            Font subtitleFont = FontFactory.getFont(FontFactory.HELVETICA, 10, MUTED_TEXT);
            Font sectionFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, DARK_TEXT);
            Font labelFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, MUTED_TEXT);
            Font valueFont = FontFactory.getFont(FontFactory.HELVETICA, 10, DARK_TEXT);
            Font totalLabelFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, DARK_TEXT);
            Font totalValueFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, TEAL);
            Font footerFont = FontFactory.getFont(FontFactory.HELVETICA_OBLIQUE, 9, MUTED_TEXT);

            // Header Table
            PdfPTable header = new PdfPTable(2);
            header.setWidthPercentage(100);
            header.setWidths(new float[]{60f, 40f});
            header.setSpacingAfter(18f);

            PdfPCell brandCell = new PdfPCell();
            brandCell.setBorder(Rectangle.NO_BORDER);
            brandCell.addElement(new Paragraph("MediDesk Clinic", titleFont));
            brandCell.addElement(new Paragraph("Official Clinic Invoice", subtitleFont));
            header.addCell(brandCell);

            PdfPCell metaCell = new PdfPCell();
            metaCell.setBorder(Rectangle.NO_BORDER);
            metaCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
            Paragraph invNoPara = new Paragraph("Invoice #: " + valueOrFallback(invoice.getInvoiceNo()), sectionFont);
            invNoPara.setAlignment(Element.ALIGN_RIGHT);
            metaCell.addElement(invNoPara);

            Paragraph issuedPara = new Paragraph(
                    "Issue Date: " + formatDate(invoice.getIssuedAt()), valueFont);
            issuedPara.setAlignment(Element.ALIGN_RIGHT);
            metaCell.addElement(issuedPara);

            boolean isPaid = invoice.getStatus() == InvoiceStatus.PAID;
            Font statusFont = FontFactory.getFont(
                    FontFactory.HELVETICA_BOLD, 10, isPaid ? PAID_TEXT : PENDING_TEXT);
            PdfPTable statusBox = new PdfPTable(1);
            statusBox.setHorizontalAlignment(Element.ALIGN_RIGHT);
            statusBox.setWidthPercentage(55);
            statusBox.setSpacingBefore(6f);
            PdfPCell statusCell = new PdfPCell(new Phrase("STATUS: " + invoice.getStatus().name(), statusFont));
            statusCell.setHorizontalAlignment(Element.ALIGN_CENTER);
            statusCell.setBackgroundColor(isPaid ? PAID_BG : PENDING_BG);
            statusCell.setBorderColor(BORDER_COLOR);
            statusCell.setPadding(5f);
            statusBox.addCell(statusCell);
            metaCell.addElement(statusBox);

            header.addCell(metaCell);
            document.add(header);

            // Patient & Visit Snapshot Details
            Paragraph detailsHeading = new Paragraph("Patient & Visit Details", sectionFont);
            detailsHeading.setSpacingAfter(6f);
            document.add(detailsHeading);

            PdfPTable detailsTable = new PdfPTable(2);
            detailsTable.setWidthPercentage(100);
            detailsTable.setWidths(new float[]{35f, 65f});
            detailsTable.setSpacingAfter(18f);

            addDetailRow(detailsTable, "Patient Name", valueOrFallback(invoice.getPatientName()), labelFont, valueFont);
            addDetailRow(detailsTable, "Doctor Name", valueOrFallback(invoice.getDoctorName()), labelFont, valueFont);
            addDetailRow(detailsTable, "Specialization", valueOrFallback(invoice.getSpecialization()), labelFont, valueFont);
            addDetailRow(detailsTable, "Appointment Number", valueOrFallback(invoice.getAppointmentNo()), labelFont, valueFont);
            addDetailRow(detailsTable, "Appointment Date & Time", formatDateTime(invoice.getSlotStart()), labelFont, valueFont);
            document.add(detailsTable);

            // Charges Breakdown Table
            Paragraph chargesHeading = new Paragraph("Charges Breakdown", sectionFont);
            chargesHeading.setSpacingAfter(6f);
            document.add(chargesHeading);

            PdfPTable chargesTable = new PdfPTable(2);
            chargesTable.setWidthPercentage(100);
            chargesTable.setWidths(new float[]{70f, 30f});
            chargesTable.setSpacingAfter(18f);

            addHeaderCell(chargesTable, "Description", labelFont, Element.ALIGN_LEFT);
            addHeaderCell(chargesTable, "Amount", labelFont, Element.ALIGN_RIGHT);

            addChargeRow(chargesTable, "Consultation Fee", formatInr(invoice.getConsultationFee(), ""), valueFont, false);
            addChargeRow(chargesTable, "Discount", formatInr(invoice.getDiscountAmount(), "-"), valueFont, false);
            addChargeRow(chargesTable, "Tax", formatInr(invoice.getTaxAmount(), "+"), valueFont, false);
            addChargeRow(chargesTable, "Total Amount", formatInr(invoice.getTotalAmount(), ""), totalLabelFont, totalValueFont, true);
            document.add(chargesTable);

            // Payment Section if PAID
            if (isPaid) {
                Paragraph payHeading = new Paragraph("Payment Details", sectionFont);
                payHeading.setSpacingAfter(6f);
                document.add(payHeading);

                if (payments != null && !payments.isEmpty()) {
                    PdfPTable payTable = new PdfPTable(4);
                    payTable.setWidthPercentage(100);
                    payTable.setWidths(new float[]{22f, 28f, 28f, 22f});
                    payTable.setSpacingAfter(18f);

                    addHeaderCell(payTable, "Method", labelFont, Element.ALIGN_LEFT);
                    addHeaderCell(payTable, "Payment Date", labelFont, Element.ALIGN_LEFT);
                    addHeaderCell(payTable, "Reference", labelFont, Element.ALIGN_LEFT);
                    addHeaderCell(payTable, "Amount", labelFont, Element.ALIGN_RIGHT);

                    for (Payment p : payments) {
                        addBodyCell(payTable, p.getMethod() != null ? p.getMethod().name() : NOT_AVAILABLE, valueFont, Element.ALIGN_LEFT);
                        addBodyCell(payTable, formatDateTime(p.getPaidAt()), valueFont, Element.ALIGN_LEFT);
                        addBodyCell(payTable, valueOrFallback(p.getTransactionRef(), "N/A"), valueFont, Element.ALIGN_LEFT);
                        addBodyCell(payTable, formatInr(p.getAmount(), ""), valueFont, Element.ALIGN_RIGHT);
                    }
                    document.add(payTable);
                } else {
                    Paragraph fallbackPay = new Paragraph("Payment recorded (details not available).", valueFont);
                    fallbackPay.setSpacingAfter(18f);
                    document.add(fallbackPay);
                }
            }

            // Footer
            Paragraph footer = new Paragraph("System-generated invoice. Demo data only.", footerFont);
            footer.setAlignment(Element.ALIGN_CENTER);
            footer.setSpacingBefore(12f);
            document.add(footer);

            document.close();
            return out.toByteArray();
        } catch (DocumentException ex) {
            throw new IllegalStateException("Failed to render PDF for invoice " + invoice.getInvoiceNo(), ex);
        } finally {
            if (document.isOpen()) {
                document.close();
            }
        }
    }

    private void addDetailRow(PdfPTable table, String label, String value, Font labelFont, Font valueFont) {
        PdfPCell lCell = new PdfPCell(new Phrase(label, labelFont));
        lCell.setBackgroundColor(SURFACE_ALT);
        lCell.setBorderColor(BORDER_COLOR);
        lCell.setPadding(6f);
        table.addCell(lCell);

        PdfPCell vCell = new PdfPCell(new Phrase(value, valueFont));
        vCell.setBorderColor(BORDER_COLOR);
        vCell.setPadding(6f);
        table.addCell(vCell);
    }

    private void addHeaderCell(PdfPTable table, String text, Font font, int align) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBackgroundColor(SURFACE_ALT);
        cell.setBorderColor(BORDER_COLOR);
        cell.setHorizontalAlignment(align);
        cell.setPadding(7f);
        table.addCell(cell);
    }

    private void addBodyCell(PdfPTable table, String text, Font font, int align) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBorderColor(BORDER_COLOR);
        cell.setHorizontalAlignment(align);
        cell.setPadding(6f);
        table.addCell(cell);
    }

    private void addChargeRow(PdfPTable table, String label, String amount, Font font, boolean highlight) {
        addChargeRow(table, label, amount, font, font, highlight);
    }

    private void addChargeRow(PdfPTable table,
                              String label,
                              String amount,
                              Font labelFont,
                              Font amountFont,
                              boolean highlight) {
        PdfPCell lCell = new PdfPCell(new Phrase(label, labelFont));
        lCell.setBorderColor(BORDER_COLOR);
        lCell.setPadding(7f);
        if (highlight) {
            lCell.setBackgroundColor(SURFACE_ALT);
        }
        table.addCell(lCell);

        PdfPCell aCell = new PdfPCell(new Phrase(amount, amountFont));
        aCell.setBorderColor(BORDER_COLOR);
        aCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        aCell.setPadding(7f);
        if (highlight) {
            aCell.setBackgroundColor(SURFACE_ALT);
        }
        table.addCell(aCell);
    }

    private String formatInr(BigDecimal amount, String signPrefix) {
        BigDecimal scaled = (amount != null ? amount : BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        return signPrefix + "INR " + scaled.toPlainString();
    }

    private String formatDate(LocalDateTime dateTime) {
        return dateTime != null ? dateTime.format(DATE_FMT) : NOT_AVAILABLE;
    }

    private String formatDateTime(LocalDateTime dateTime) {
        return dateTime != null ? dateTime.format(DATE_TIME_FMT) : NOT_AVAILABLE;
    }

    private String valueOrFallback(String value) {
        return valueOrFallback(value, NOT_AVAILABLE);
    }

    private String valueOrFallback(String value, String fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        return value.trim();
    }
}
