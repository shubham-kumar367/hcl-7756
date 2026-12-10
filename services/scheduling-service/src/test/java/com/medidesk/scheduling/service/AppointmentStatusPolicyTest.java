package com.medidesk.scheduling.service;

import com.medidesk.scheduling.enums.AppointmentStatus;
import com.medidesk.scheduling.exception.InvalidStatusTransitionException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AppointmentStatusPolicyTest {

    private final AppointmentStatusPolicy policy = new AppointmentStatusPolicy();

    @Test
    void validTransitions_succeed() {
        assertDoesNotThrow(() -> policy.validateTransition(AppointmentStatus.BOOKED, AppointmentStatus.CONFIRMED));
        assertDoesNotThrow(() -> policy.validateTransition(AppointmentStatus.BOOKED, AppointmentStatus.CANCELLED));
        assertDoesNotThrow(() -> policy.validateTransition(AppointmentStatus.CONFIRMED, AppointmentStatus.CHECKED_IN));
        assertDoesNotThrow(() -> policy.validateTransition(AppointmentStatus.CONFIRMED, AppointmentStatus.CANCELLED));
        assertDoesNotThrow(() -> policy.validateTransition(AppointmentStatus.CONFIRMED, AppointmentStatus.NO_SHOW));
        assertDoesNotThrow(() -> policy.validateTransition(AppointmentStatus.CHECKED_IN, AppointmentStatus.COMPLETED));
    }

    @Test
    void invalidTransitions_throwInvalidStatusTransitionException() {
        assertThrows(InvalidStatusTransitionException.class,
                () -> policy.validateTransition(AppointmentStatus.BOOKED, AppointmentStatus.COMPLETED));
        assertThrows(InvalidStatusTransitionException.class,
                () -> policy.validateTransition(AppointmentStatus.BOOKED, AppointmentStatus.CHECKED_IN));
        assertThrows(InvalidStatusTransitionException.class,
                () -> policy.validateTransition(AppointmentStatus.BOOKED, AppointmentStatus.NO_SHOW));
        assertThrows(InvalidStatusTransitionException.class,
                () -> policy.validateTransition(AppointmentStatus.CHECKED_IN, AppointmentStatus.CANCELLED));
        assertThrows(InvalidStatusTransitionException.class,
                () -> policy.validateTransition(AppointmentStatus.COMPLETED, AppointmentStatus.CANCELLED));
        assertThrows(InvalidStatusTransitionException.class,
                () -> policy.validateTransition(AppointmentStatus.CANCELLED, AppointmentStatus.BOOKED));
        assertThrows(InvalidStatusTransitionException.class,
                () -> policy.validateTransition(AppointmentStatus.NO_SHOW, AppointmentStatus.COMPLETED));
    }
}
