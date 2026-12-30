package com.medidesk.scheduling.repository;

import com.medidesk.scheduling.entity.AppointmentStatusHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface StatusHistoryRepository extends JpaRepository<AppointmentStatusHistory, Long> {

    List<AppointmentStatusHistory> findByAppointmentIdOrderByChangedAtAscIdAsc(Long appointmentId);

    Optional<AppointmentStatusHistory> findFirstByAppointmentIdAndNewStatusOrderByChangedAtDescIdDesc(
            Long appointmentId, String newStatus);

    @Query("""
            SELECT h FROM AppointmentStatusHistory h
            WHERE h.appointment.id IN :appointmentIds
              AND h.newStatus = :newStatus
            ORDER BY h.changedAt DESC, h.id DESC
            """)
    List<AppointmentStatusHistory> findLatestStatusEntries(
            @Param("appointmentIds") Collection<Long> appointmentIds,
            @Param("newStatus") String newStatus);
}
