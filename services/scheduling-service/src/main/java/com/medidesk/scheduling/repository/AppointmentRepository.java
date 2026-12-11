package com.medidesk.scheduling.repository;

import com.medidesk.scheduling.entity.Appointment;
import com.medidesk.scheduling.enums.AppointmentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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

    @Query("""
            SELECT COUNT(a) > 0 FROM Appointment a
            WHERE a.doctorId = :doctorId
              AND a.status <> :cancelledStatus
              AND a.slotStart < :slotEnd
              AND a.slotEnd > :slotStart
            """)
    boolean existsActiveDoctorSlotConflict(@Param("doctorId") Long doctorId,
                                           @Param("slotStart") LocalDateTime slotStart,
                                           @Param("slotEnd") LocalDateTime slotEnd,
                                           @Param("cancelledStatus") AppointmentStatus cancelledStatus);

    @Query("""
            SELECT COUNT(a) > 0 FROM Appointment a
            WHERE a.patientId = :patientId
              AND a.status <> :cancelledStatus
              AND a.slotStart < :slotEnd
              AND a.slotEnd > :slotStart
            """)
    boolean existsOverlappingPatientAppointment(@Param("patientId") Long patientId,
                                                @Param("slotStart") LocalDateTime slotStart,
                                                @Param("slotEnd") LocalDateTime slotEnd,
                                                @Param("cancelledStatus") AppointmentStatus cancelledStatus);

    @Query("""
            SELECT a FROM Appointment a
            WHERE (:status IS NULL OR a.status = :status)
              AND (:doctorId IS NULL OR a.doctorId = :doctorId)
              AND (:patientId IS NULL OR a.patientId = :patientId)
              AND (:dayStart IS NULL OR a.slotStart >= :dayStart)
              AND (:dayEnd IS NULL OR a.slotStart < :dayEnd)
            """)
    Page<Appointment> searchAppointments(@Param("status") AppointmentStatus status,
                                         @Param("doctorId") Long doctorId,
                                         @Param("patientId") Long patientId,
                                         @Param("dayStart") LocalDateTime dayStart,
                                         @Param("dayEnd") LocalDateTime dayEnd,
                                         Pageable pageable);

    @Query("""
            SELECT a FROM Appointment a
            WHERE a.slotStart >= :rangeStart
              AND a.slotStart < :rangeEnd
            ORDER BY a.slotStart ASC
            """)
    List<Appointment> findAllInDateRange(@Param("rangeStart") LocalDateTime rangeStart,
                                         @Param("rangeEnd") LocalDateTime rangeEnd);

    @Query("""
            SELECT a FROM Appointment a
            WHERE a.slotStart >= :dayStart
              AND a.slotStart < :dayEnd
              AND a.status IN :statuses
            ORDER BY a.slotStart ASC
            """)
    List<Appointment> findForReminders(@Param("dayStart") LocalDateTime dayStart,
                                       @Param("dayEnd") LocalDateTime dayEnd,
                                       @Param("statuses") List<AppointmentStatus> statuses);
}
