package com.medidesk.billing.repository;

import com.medidesk.billing.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    List<Payment> findByInvoiceIdOrderByPaidAtAscIdAsc(Long invoiceId);

    @Query("""
            SELECT p FROM Payment p
            WHERE p.paidAt >= :rangeStart
              AND p.paidAt < :rangeEnd
            ORDER BY p.paidAt ASC
            """)
    List<Payment> findAllPaidInRange(@Param("rangeStart") LocalDateTime rangeStart,
                                     @Param("rangeEnd") LocalDateTime rangeEnd);
}
