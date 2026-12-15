package com.medidesk.billing.messaging;

import com.medidesk.common.event.InvoiceCreatedEvent;

public record InvoiceCreatedDomainEvent(InvoiceCreatedEvent payload) {
}
