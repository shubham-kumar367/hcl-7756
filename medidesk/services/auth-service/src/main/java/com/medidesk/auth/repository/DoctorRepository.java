package com.medidesk.auth.repository;

import com.medidesk.auth.entity.Doctor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface DoctorRepository extends JpaRepository<Doctor, Long> {

    @EntityGraph(attributePaths = "user")
    Optional<Doctor> findByUserId(Long userId);

    @EntityGraph(attributePaths = "user")
    List<Doctor> findByUserIdIn(Collection<Long> userIds);

    @EntityGraph(attributePaths = "user")
    Optional<Doctor> findWithUserById(Long id);

    @EntityGraph(attributePaths = "user")
    @Query("""
            SELECT d FROM Doctor d
            WHERE (:activeOnly = FALSE OR (d.active = TRUE AND d.user.active = TRUE))
              AND (:specialization IS NULL OR :specialization = ''
                   OR LOWER(d.specialization) LIKE LOWER(CONCAT('%', :specialization, '%')))
            """)
    Page<Doctor> searchDoctors(@Param("specialization") String specialization,
                               @Param("activeOnly") boolean activeOnly,
                               Pageable pageable);
}
