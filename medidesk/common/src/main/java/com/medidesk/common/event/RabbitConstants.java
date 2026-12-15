package com.medidesk.common.event;

public final class RabbitConstants {

    public static final String EXCHANGE_NAME = "medidesk.events";

    public static final String APPOINTMENT_BOOKED = "appointment.booked";
    public static final String APPOINTMENT_CANCELLED = "appointment.cancelled";
    public static final String APPOINTMENT_COMPLETED = "appointment.completed";
    public static final String APPOINTMENT_REMINDER = "appointment.reminder";
    public static final String INVOICE_CREATED = "invoice.created";
    public static final String INVOICE_PAID = "invoice.paid";

    private RabbitConstants() {
    }
}
