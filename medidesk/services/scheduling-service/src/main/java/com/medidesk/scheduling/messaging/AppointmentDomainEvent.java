package com.medidesk.scheduling.messaging;

import com.medidesk.common.event.AppointmentEvent;

public record AppointmentDomainEvent(
        String routingKey,
        AppointmentEvent payload
) {
}
