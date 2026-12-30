package com.medidesk.scheduling.repository;

import com.medidesk.scheduling.entity.Feedback;
import com.medidesk.scheduling.enums.FeedbackStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface FeedbackRepository extends JpaRepository<Feedback, Long> {

    Optional<Feedback> findByAppointmentId(Long appointmentId);

    boolean existsByAppointmentId(Long appointmentId);

    List<Feedback> findByAppointmentIdIn(Collection<Long> appointmentIds);

    Page<Feedback> findByDoctorIdAndStatusOrderByCreatedAtDescIdDesc(
            Long doctorId, FeedbackStatus status, Pageable pageable);

    @Query("""
            SELECT f FROM Feedback f
            WHERE (:doctorId IS NULL OR f.doctorId = :doctorId)
              AND (:rating IS NULL OR f.rating = :rating)
            ORDER BY f.createdAt DESC, f.id DESC
            """)
    Page<Feedback> searchAdminFeedback(
            @Param("doctorId") Long doctorId,
            @Param("rating") Integer rating,
            Pageable pageable);

    @Query("""
            SELECT COALESCE(AVG(CAST(f.rating AS double)), 0)
            FROM Feedback f
            """)
    Double computeOverallAverageRating();

    long count();
}
