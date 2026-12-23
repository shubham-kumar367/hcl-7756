package com.medidesk.auth.repository;

import com.medidesk.auth.entity.Patient;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PatientRepository extends JpaRepository<Patient, Long> {

    @EntityGraph(attributePaths = "user")
    Optional<Patient> findByUserId(Long userId);

    @EntityGraph(attributePaths = "user")
    List<Patient> findByUserIdIn(Collection<Long> userIds);

    @EntityGraph(attributePaths = "user")
    Optional<Patient> findWithUserById(Long id);

    @EntityGraph(attributePaths = "user")
    @Query("""
            SELECT p FROM Patient p
            WHERE p.user.active = TRUE
              AND (:query IS NULL OR :query = ''
                   OR LOWER(p.user.fullName) LIKE LOWER(CONCAT('%', :query, '%'))
                   OR LOWER(p.user.email) LIKE LOWER(CONCAT('%', :query, '%')))
            """)
    Page<Patient> searchActivePatients(@Param("query") String query, Pageable pageable);
}
