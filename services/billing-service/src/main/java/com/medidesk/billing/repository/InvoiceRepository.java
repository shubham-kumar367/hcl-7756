package com.medidesk.billing.repository;

import com.medidesk.billing.entity.Invoice;
import com.medidesk.billing.enums.InvoiceStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {

    Optional<Invoice> findByAppointmentId(Long appointmentId);

    @Query("""
            SELECT i FROM Invoice i
            WHERE (:status IS NULL OR i.status = :status)
              AND (:patientId IS NULL OR i.patientId = :patientId)
              AND (:doctorId IS NULL OR i.doctorId = :doctorId)
            """)
    Page<Invoice> searchInvoices(@Param("status") InvoiceStatus status,
                                 @Param("patientId") Long patientId,
                                 @Param("doctorId") Long doctorId,
                                 Pageable pageable);

    @Query("""
            SELECT i FROM Invoice i
            WHERE i.issuedAt >= :rangeStart
              AND i.issuedAt < :rangeEnd
            ORDER BY i.issuedAt ASC
            """)
    List<Invoice> findAllIssuedInRange(@Param("rangeStart") LocalDateTime rangeStart,
                                       @Param("rangeEnd") LocalDateTime rangeEnd);
}
