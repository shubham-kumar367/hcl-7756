package com.medidesk.scheduling.service;

import com.medidesk.scheduling.enums.AppointmentStatus;
import com.medidesk.scheduling.exception.InvalidStatusTransitionException;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

/**
 * Enforces the appointment status state machine defined in the MediDesk blueprint.
 */
@Component
public class AppointmentStatusPolicy {

    private static final Map<AppointmentStatus, Set<AppointmentStatus>> ALLOWED_TRANSITIONS;

    static {
        Map<AppointmentStatus, Set<AppointmentStatus>> map = new EnumMap<>(AppointmentStatus.class);
        map.put(AppointmentStatus.BOOKED, Set.of(AppointmentStatus.CONFIRMED, AppointmentStatus.CANCELLED));
        map.put(AppointmentStatus.CONFIRMED, Set.of(
                AppointmentStatus.CHECKED_IN,
                AppointmentStatus.CANCELLED,
                AppointmentStatus.NO_SHOW
        ));
        map.put(AppointmentStatus.CHECKED_IN, Set.of(AppointmentStatus.COMPLETED));
        map.put(AppointmentStatus.COMPLETED, Set.of());
        map.put(AppointmentStatus.CANCELLED, Set.of());
        map.put(AppointmentStatus.NO_SHOW, Set.of());
        ALLOWED_TRANSITIONS = Map.copyOf(map);
    }

    public boolean canTransition(AppointmentStatus from, AppointmentStatus to) {
        if (from == null || to == null) {
            return false;
        }
        return ALLOWED_TRANSITIONS.getOrDefault(from, Set.of()).contains(to);
    }

    public void validateTransition(AppointmentStatus from, AppointmentStatus to) {
        if (!canTransition(from, to)) {
            throw new InvalidStatusTransitionException(
                    "Invalid status transition from " + from + " to " + to);
        }
    }
}
