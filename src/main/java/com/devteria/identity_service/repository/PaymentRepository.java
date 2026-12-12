package com.devteria.identity_service.repository;

import com.devteria.identity_service.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;

public interface PaymentRepository extends JpaRepository<Payment, String> {
    /** The highest receipt number, e.g. BL00042, or null when there is none yet. */
    @Query("select max(p.code) from Payment p")
    String findMaxCode();

    List<Payment> findByInvoiceIdOrderByPaidAtAsc(String invoiceId);

    boolean existsByInvoiceId(String invoiceId);

    /** Payments of all invoices of a student, newest first (PH-08 history). */
    @Query("select p from Payment p where p.invoice.student.id = :studentId order by p.paidAt desc")
    List<Payment> findByStudentId(String studentId);

    @Query("select coalesce(sum(p.amount), 0) from Payment p where p.paidAt >= :from and p.paidAt < :to")
    long sumPaidBetween(Instant from, Instant to);
}
