package com.medidesk.scheduling.service;

import com.medidesk.scheduling.client.AuthDoctorGateway;
import com.medidesk.scheduling.client.AuthDoctorResponse;
import com.medidesk.scheduling.dto.response.SlotResponse;
import com.medidesk.scheduling.entity.Appointment;
import com.medidesk.scheduling.entity.DoctorAvailability;
import com.medidesk.scheduling.enums.AppointmentStatus;
import com.medidesk.scheduling.repository.AppointmentRepository;
import com.medidesk.scheduling.repository.AvailabilityRepository;
import com.medidesk.scheduling.repository.LeaveRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SlotServiceTest {

    @Mock
    private AvailabilityRepository availabilityRepository;
    @Mock
    private LeaveRepository leaveRepository;
    @Mock
    private AppointmentRepository appointmentRepository;
    @Mock
    private AuthDoctorGateway authDoctorGateway;

    private Clock fixedClock;
    private SlotService slotService;

    private final AuthDoctorResponse activeDoctor = new AuthDoctorResponse(
            1L, 10L, "Dr. Sharma", "General Medicine", new BigDecimal("500.00"), true
    );

    @BeforeEach
    void setUp() {
        // 2026-12-10 10:10 AM IST (Thursday)
        fixedClock = Clock.fixed(
                LocalDateTime.of(2026, 12, 10, 10, 10).toInstant(ZoneOffset.ofHoursMinutes(5, 30)),
                ZoneOffset.ofHoursMinutes(5, 30)
        );
        slotService = new SlotService(
                availabilityRepository, leaveRepository, appointmentRepository, authDoctorGateway, fixedClock, 30
        );
    }

    @Test
    void getAvailableSlots_generatesSlotsFromAvailabilityAndSkipsRemainder() {
        LocalDate tomorrow = LocalDate.of(2026, 12, 11); // Friday (dayOfWeek = 5)
        DoctorAvailability window = availability(1L, 5, LocalTime.of(9, 0), LocalTime.of(10, 50), 30);

        when(authDoctorGateway.getDoctor(1L)).thenReturn(activeDoctor);
        when(leaveRepository.existsByDoctorIdAndLeaveDate(1L, tomorrow)).thenReturn(false);
        when(availabilityRepository.findByDoctorIdAndDayOfWeekOrderByStartTimeAsc(1L, (byte) 5))
                .thenReturn(List.of(window));
        when(appointmentRepository.findActiveDoctorAppointmentsForDay(eq(1L), any(), any(), eq(AppointmentStatus.CANCELLED)))
                .thenReturn(List.of());

        List<SlotResponse> slots = slotService.getAvailableSlots(1L, tomorrow);

        // 09:00-09:30, 09:30-10:00, 10:00-10:30 (10:30-11:00 exceeds 10:50)
        assertEquals(3, slots.size());
        assertEquals(LocalDateTime.of(tomorrow, LocalTime.of(9, 0)), slots.get(0).slotStart());
        assertEquals(LocalDateTime.of(tomorrow, LocalTime.of(10, 30)), slots.get(2).slotEnd());
    }

    @Test
    void getAvailableSlots_excludesAlreadyBookedSlots() {
        LocalDate tomorrow = LocalDate.of(2026, 12, 11);
        DoctorAvailability window = availability(1L, 5, LocalTime.of(9, 0), LocalTime.of(10, 30), 30);

        Appointment booked = new Appointment();
        booked.setSlotStart(LocalDateTime.of(tomorrow, LocalTime.of(9, 30)));
        booked.setSlotEnd(LocalDateTime.of(tomorrow, LocalTime.of(10, 0)));
        booked.setStatus(AppointmentStatus.BOOKED);

        when(authDoctorGateway.getDoctor(1L)).thenReturn(activeDoctor);
        when(leaveRepository.existsByDoctorIdAndLeaveDate(1L, tomorrow)).thenReturn(false);
        when(availabilityRepository.findByDoctorIdAndDayOfWeekOrderByStartTimeAsc(1L, (byte) 5))
                .thenReturn(List.of(window));
        when(appointmentRepository.findActiveDoctorAppointmentsForDay(eq(1L), any(), any(), eq(AppointmentStatus.CANCELLED)))
                .thenReturn(List.of(booked));

        List<SlotResponse> slots = slotService.getAvailableSlots(1L, tomorrow);

        assertEquals(2, slots.size());
        assertEquals(LocalTime.of(9, 0), slots.get(0).slotStart().toLocalTime());
        assertEquals(LocalTime.of(10, 0), slots.get(1).slotStart().toLocalTime());
    }

    @Test
    void getAvailableSlots_excludesPastSlotsForToday() {
        LocalDate today = LocalDate.of(2026, 12, 10); // clock is 10:10
        DoctorAvailability window = availability(1L, 4, LocalTime.of(9, 30), LocalTime.of(11, 30), 30);

        when(authDoctorGateway.getDoctor(1L)).thenReturn(activeDoctor);
        when(leaveRepository.existsByDoctorIdAndLeaveDate(1L, today)).thenReturn(false);
        when(availabilityRepository.findByDoctorIdAndDayOfWeekOrderByStartTimeAsc(1L, (byte) 4))
                .thenReturn(List.of(window));
        when(appointmentRepository.findActiveDoctorAppointmentsForDay(eq(1L), any(), any(), eq(AppointmentStatus.CANCELLED)))
                .thenReturn(List.of());

        List<SlotResponse> slots = slotService.getAvailableSlots(1L, today);

        // 09:30 and 10:00 are before 10:10 -> skipped; 10:30 and 11:00 remain
        assertEquals(2, slots.size());
        assertEquals(LocalTime.of(10, 30), slots.get(0).slotStart().toLocalTime());
        assertEquals(LocalTime.of(11, 0), slots.get(1).slotStart().toLocalTime());
    }

    @Test
    void getAvailableSlots_returnsEmptyOnLeaveDay() {
        LocalDate tomorrow = LocalDate.of(2026, 12, 11);
        when(authDoctorGateway.getDoctor(1L)).thenReturn(activeDoctor);
        when(leaveRepository.existsByDoctorIdAndLeaveDate(1L, tomorrow)).thenReturn(true);

        List<SlotResponse> slots = slotService.getAvailableSlots(1L, tomorrow);

        assertTrue(slots.isEmpty());
        verify(availabilityRepository, never()).findByDoctorIdAndDayOfWeekOrderByStartTimeAsc(any(), anyByte());
    }

    @Test
    void getAvailableSlots_returnsEmptyOutsideBookingWindowOrPastDate() {
        when(authDoctorGateway.getDoctor(1L)).thenReturn(activeDoctor);

        assertTrue(slotService.getAvailableSlots(1L, LocalDate.of(2026, 12, 9)).isEmpty());
        assertTrue(slotService.getAvailableSlots(1L, LocalDate.of(2027, 1, 15)).isEmpty());
    }

    @Test
    void getAvailableSlots_returnsEmptyWhenDoctorInactive() {
        when(authDoctorGateway.getDoctor(1L)).thenReturn(
                new AuthDoctorResponse(1L, 10L, "Dr. Sharma", "General", new BigDecimal("500.00"), false)
        );

        List<SlotResponse> slots = slotService.getAvailableSlots(1L, LocalDate.of(2026, 12, 11));

        assertTrue(slots.isEmpty());
    }

    private DoctorAvailability availability(Long doctorId, int dayOfWeek, LocalTime start, LocalTime end, int minutes) {
        DoctorAvailability a = new DoctorAvailability();
        a.setDoctorId(doctorId);
        a.setDayOfWeek((byte) dayOfWeek);
        a.setStartTime(start);
        a.setEndTime(end);
        a.setSlotMinutes(minutes);
        return a;
    }
}
