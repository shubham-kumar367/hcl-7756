package com.medidesk.scheduling.dto.response;

import com.medidesk.scheduling.enums.AppointmentStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public record DailyReportResponse(
        LocalDate date,
        long totalAppointments,
        Map<AppointmentStatus, Long> countsByStatus,
        long noShowCount,
        BigDecimal noShowRate,
        List<DailyTrendPoint> last7Days
) {
    public record DailyTrendPoint(
            LocalDate date,
            long total,
            long completed,
            long cancelled,
            long noShow
    ) {
    }
}
