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
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class SlotService {

    private final AvailabilityRepository availabilityRepository;
    private final LeaveRepository leaveRepository;
    private final AppointmentRepository appointmentRepository;
    private final AuthDoctorGateway authDoctorGateway;
    private final Clock clock;
    private final int bookingWindowDays;

    public SlotService(AvailabilityRepository availabilityRepository,
                       LeaveRepository leaveRepository,
                       AppointmentRepository appointmentRepository,
                       AuthDoctorGateway authDoctorGateway,
                       Clock clock,
                       @Value("${medidesk.scheduling.booking-window-days:30}") int bookingWindowDays) {
        this.availabilityRepository = availabilityRepository;
        this.leaveRepository = leaveRepository;
        this.appointmentRepository = appointmentRepository;
        this.authDoctorGateway = authDoctorGateway;
        this.clock = clock;
        this.bookingWindowDays = bookingWindowDays;
    }

    @Transactional(readOnly = true)
    public List<SlotResponse> getAvailableSlots(Long doctorId, LocalDate date) {
        AuthDoctorResponse doctor = authDoctorGateway.getDoctor(doctorId);
        if (!doctor.active()) {
            return List.of();
        }

        LocalDate today = LocalDate.now(clock);
        if (date.isBefore(today) || date.isAfter(today.plusDays(bookingWindowDays))) {
            return List.of();
        }

        if (leaveRepository.existsByDoctorIdAndLeaveDate(doctorId, date)) {
            return List.of();
        }

        byte dayOfWeek = (byte) date.getDayOfWeek().getValue();
        List<DoctorAvailability> windows = availabilityRepository
                .findByDoctorIdAndDayOfWeekOrderByStartTimeAsc(doctorId, dayOfWeek);
        if (windows.isEmpty()) {
            return List.of();
        }

        List<Appointment> activeBookings = appointmentRepository.findActiveDoctorAppointmentsForDay(
                doctorId,
                date.atStartOfDay(),
                date.plusDays(1).atStartOfDay(),
                AppointmentStatus.CANCELLED
        );

        LocalDateTime now = LocalDateTime.now(clock);
        List<SlotResponse> freeSlots = new ArrayList<>();

        for (DoctorAvailability window : windows) {
            int duration = window.getSlotMinutes();
            LocalTime cursor = window.getStartTime();
            while (!cursor.plusMinutes(duration).isAfter(window.getEndTime())) {
                LocalDateTime slotStart = LocalDateTime.of(date, cursor);
                LocalDateTime slotEnd = slotStart.plusMinutes(duration);

                if (slotStart.isAfter(now) && !overlapsAnyBooking(slotStart, slotEnd, activeBookings)) {
                    freeSlots.add(new SlotResponse(doctorId, slotStart, slotEnd, duration, true));
                }
                cursor = cursor.plusMinutes(duration);
            }
        }

        return freeSlots;
    }

    private boolean overlapsAnyBooking(LocalDateTime slotStart,
                                       LocalDateTime slotEnd,
                                       List<Appointment> activeBookings) {
        return activeBookings.stream().anyMatch(booking ->
                slotStart.isBefore(booking.getSlotEnd())
                        && slotEnd.isAfter(booking.getSlotStart()));
    }
}
