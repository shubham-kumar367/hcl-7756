package com.medidesk.scheduling.service;

import com.medidesk.scheduling.dto.response.DailyReportResponse;
import com.medidesk.scheduling.entity.Appointment;
import com.medidesk.scheduling.enums.AppointmentStatus;
import com.medidesk.scheduling.repository.AppointmentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReportServiceTest {

    @Mock
    private AppointmentRepository appointmentRepository;

    private ReportService reportService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(
                LocalDateTime.of(2026, 12, 11, 10, 0).toInstant(ZoneOffset.UTC),
                ZoneOffset.UTC
        );
        reportService = new ReportService(appointmentRepository, clock);
    }

    @Test
    void getDailyReport_computesCountsNoShowRateAnd7DayTrend() {
        LocalDate target = LocalDate.of(2026, 12, 11);
        List<Appointment> items = List.of(
                appt(target, AppointmentStatus.COMPLETED),
                appt(target, AppointmentStatus.COMPLETED),
                appt(target, AppointmentStatus.NO_SHOW),
                appt(target, AppointmentStatus.BOOKED),
                appt(target.minusDays(1), AppointmentStatus.CANCELLED)
        );
        when(appointmentRepository.findAllInDateRange(any(), any())).thenReturn(items);

        DailyReportResponse report = reportService.getDailyReport(target);

        assertEquals(target, report.date());
        assertEquals(4L, report.totalAppointments());
        assertEquals(2L, report.countsByStatus().get(AppointmentStatus.COMPLETED));
        assertEquals(1L, report.countsByStatus().get(AppointmentStatus.NO_SHOW));
        assertEquals(1L, report.noShowCount());
        assertEquals(new BigDecimal("25.00"), report.noShowRate());
        assertEquals(7, report.last7Days().size());
        assertEquals(1L, report.last7Days().get(5).cancelled());
        assertEquals(4L, report.last7Days().get(6).total());
    }

    @Test
    void getDailyReport_emptyDay_returnsZeroNoShowRate() {
        when(appointmentRepository.findAllInDateRange(any(), any())).thenReturn(List.of());

        DailyReportResponse report = reportService.getDailyReport(null);

        assertEquals(LocalDate.of(2026, 12, 11), report.date());
        assertEquals(0L, report.totalAppointments());
        assertEquals(new BigDecimal("0.00"), report.noShowRate());
    }

    @Test
    void exportDailyReportCsv_containsHeadersSummaryAnd7DayTrend() {
        LocalDate target = LocalDate.of(2026, 12, 11);
        List<Appointment> items = List.of(
                appt(target, AppointmentStatus.COMPLETED),
                appt(target, AppointmentStatus.NO_SHOW)
        );
        when(appointmentRepository.findAllInDateRange(any(), any())).thenReturn(items);

        ReportService.DailyReportCsv csv = reportService.exportDailyReportCsv(target);
        String text = new String(csv.content(), java.nio.charset.StandardCharsets.UTF_8);

        assertEquals(target, csv.date());
        assertTrue(text.contains("Date,Total Appointments,BOOKED,CONFIRMED,CHECKED_IN,COMPLETED,CANCELLED,NO_SHOW,No-Show Rate (%)"));
        assertTrue(text.contains("2026-12-11,2,0,0,0,1,0,1,50.00"));
        assertTrue(text.contains("Trend Date,Total,Completed,Cancelled,No-Show"));
    }

    private Appointment appt(LocalDate date, AppointmentStatus status) {
        Appointment a = new Appointment();
        a.setSlotStart(date.atTime(10, 0));
        a.setSlotEnd(date.atTime(10, 30));
        a.setStatus(status);
        return a;
    }
}
