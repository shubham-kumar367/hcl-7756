package com.medidesk.billing.messaging;

import com.medidesk.common.event.InvoicePaidEvent;

public record InvoicePaidDomainEvent(InvoicePaidEvent payload) {
}
