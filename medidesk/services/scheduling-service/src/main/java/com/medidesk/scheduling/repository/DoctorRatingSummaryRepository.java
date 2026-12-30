package com.medidesk.scheduling.repository;

import com.medidesk.scheduling.entity.DoctorRatingSummary;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface DoctorRatingSummaryRepository extends JpaRepository<DoctorRatingSummary, Long> {

    @Modifying
    @Query(value = """
            INSERT IGNORE INTO doctor_rating_summary
                (doctor_id, rating_count, rating_sum, average_rating, count_1, count_2, count_3, count_4, count_5, updated_at)
            VALUES (:doctorId, 0, 0, NULL, 0, 0, 0, 0, 0, NOW())
            """, nativeQuery = true)
    void initRowIfAbsent(@Param("doctorId") Long doctorId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM DoctorRatingSummary s WHERE s.doctorId = :doctorId")
    Optional<DoctorRatingSummary> findByDoctorIdForUpdate(@Param("doctorId") Long doctorId);

    List<DoctorRatingSummary> findByDoctorIdIn(Collection<Long> doctorIds);
}
