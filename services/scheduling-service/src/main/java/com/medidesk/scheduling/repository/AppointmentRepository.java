package com.medidesk.scheduling.repository;

import com.medidesk.scheduling.entity.Appointment;
import com.medidesk.scheduling.enums.AppointmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    @Query("""
            SELECT a FROM Appointment a
            WHERE a.doctorId = :doctorId
              AND a.status <> :cancelledStatus
              AND a.slotStart >= :dayStart
              AND a.slotStart < :dayEnd
            ORDER BY a.slotStart ASC
            """)
    List<Appointment> findActiveDoctorAppointmentsForDay(@Param("doctorId") Long doctorId,
                                                           @Param("dayStart") LocalDateTime dayStart,
                                                           @Param("dayEnd") LocalDateTime dayEnd,
                                                           @Param("cancelledStatus") AppointmentStatus cancelledStatus);
}
