package com.medidesk.scheduling.service;

import com.medidesk.scheduling.dto.response.DailyReportResponse;
import com.medidesk.scheduling.entity.Appointment;
import com.medidesk.scheduling.enums.AppointmentStatus;
import com.medidesk.scheduling.repository.AppointmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class ReportService {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final AppointmentRepository appointmentRepository;
    private final Clock clock;

    public ReportService(AppointmentRepository appointmentRepository, Clock clock) {
        this.appointmentRepository = appointmentRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public DailyReportResponse getDailyReport(LocalDate date) {
        LocalDate targetDate = date != null ? date : LocalDate.now(clock);
        LocalDate trendStart = targetDate.minusDays(6);

        List<Appointment> rangeAppointments = appointmentRepository.findAllInDateRange(
                trendStart.atStartOfDay(),
                targetDate.plusDays(1).atStartOfDay()
        );

        Map<LocalDate, List<Appointment>> byDay = rangeAppointments.stream()
                .collect(Collectors.groupingBy(a -> a.getSlotStart().toLocalDate()));

        List<Appointment> dayAppointments = byDay.getOrDefault(targetDate, List.of());

        Map<AppointmentStatus, Long> countsByStatus = new EnumMap<>(AppointmentStatus.class);
        for (AppointmentStatus status : AppointmentStatus.values()) {
            countsByStatus.put(status, 0L);
        }
        for (Appointment appt : dayAppointments) {
            countsByStatus.merge(appt.getStatus(), 1L, Long::sum);
        }

        long total = dayAppointments.size();
        long noShowCount = countsByStatus.getOrDefault(AppointmentStatus.NO_SHOW, 0L);
        BigDecimal noShowRate = total == 0
                ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.valueOf(noShowCount)
                .multiply(HUNDRED)
                .divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP);

        List<DailyReportResponse.DailyTrendPoint> trend = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            LocalDate day = trendStart.plusDays(i);
            List<Appointment> items = byDay.getOrDefault(day, List.of());
            long completed = items.stream().filter(a -> a.getStatus() == AppointmentStatus.COMPLETED).count();
            long cancelled = items.stream().filter(a -> a.getStatus() == AppointmentStatus.CANCELLED).count();
            long noShow = items.stream().filter(a -> a.getStatus() == AppointmentStatus.NO_SHOW).count();
            trend.add(new DailyReportResponse.DailyTrendPoint(day, items.size(), completed, cancelled, noShow));
        }

        return new DailyReportResponse(targetDate, total, countsByStatus, noShowCount, noShowRate, trend);
    }

    @Transactional(readOnly = true)
    public DailyReportCsv exportDailyReportCsv(LocalDate date) {
        DailyReportResponse report = getDailyReport(date);
        StringBuilder csv = new StringBuilder();
        csv.append("Date,Total Appointments,BOOKED,CONFIRMED,CHECKED_IN,COMPLETED,CANCELLED,NO_SHOW,No-Show Rate (%)\n");
        csv.append(report.date()).append(',')
                .append(report.totalAppointments()).append(',')
                .append(report.countsByStatus().getOrDefault(AppointmentStatus.BOOKED, 0L)).append(',')
                .append(report.countsByStatus().getOrDefault(AppointmentStatus.CONFIRMED, 0L)).append(',')
                .append(report.countsByStatus().getOrDefault(AppointmentStatus.CHECKED_IN, 0L)).append(',')
                .append(report.countsByStatus().getOrDefault(AppointmentStatus.COMPLETED, 0L)).append(',')
                .append(report.countsByStatus().getOrDefault(AppointmentStatus.CANCELLED, 0L)).append(',')
                .append(report.countsByStatus().getOrDefault(AppointmentStatus.NO_SHOW, 0L)).append(',')
                .append(report.noShowRate().setScale(2, RoundingMode.HALF_UP).toPlainString())
                .append('\n');

        csv.append('\n');
        csv.append("Trend Date,Total,Completed,Cancelled,No-Show\n");
        for (DailyReportResponse.DailyTrendPoint point : report.last7Days()) {
            csv.append(point.date()).append(',')
                    .append(point.total()).append(',')
                    .append(point.completed()).append(',')
                    .append(point.cancelled()).append(',')
                    .append(point.noShow())
                    .append('\n');
        }
        return new DailyReportCsv(report.date(), csv.toString().getBytes(StandardCharsets.UTF_8));
    }

    public record DailyReportCsv(LocalDate date, byte[] content) {
    }
}
