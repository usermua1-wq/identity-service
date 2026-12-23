package com.devteria.identity_service.repository;

import com.devteria.identity_service.entity.Invoice;
import com.devteria.identity_service.enums.InvoiceStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface InvoiceRepository extends JpaRepository<Invoice, String>, JpaSpecificationExecutor<Invoice> {
    /** The highest code, e.g. PT00042, or null when there is none yet. */
    @Query("select max(i.code) from Invoice i")
    String findMaxCode();

    /** Whether the billing run for that month happened (any invoice, even voided or a draft). */
    boolean existsByPeriod(String period);

    List<Invoice> findByPeriodAndStatusNot(String period, InvoiceStatus status);

    @Query("select i from Invoice i where i.student.id = :studentId and i.period = :period and i.status <> 'VOID'")
    Optional<Invoice> findCurrent(String studentId, String period);

    /** The student's open invoice before that month: issued, not voided, not yet carried into a newer one. */
    @Query("""
            select i from Invoice i
            where i.student.id = :studentId and i.period < :period and i.carriedToId is null
              and i.status not in ('DRAFT', 'VOID')
            order by i.period desc
            """)
    List<Invoice> findOpenBefore(String studentId, String period);

    /** Issued invoices past their due date with money left, not carried into a newer one. */
    @Query("""
            select i from Invoice i
            where i.status in ('ISSUED', 'PARTIAL') and i.dueDate < :today and i.carriedToId is null
              and i.amountDue > i.paidAmount
            order by i.id
            """)
    List<Invoice> findNewlyOverdue(LocalDate today);

    /** PH-11: open invoices due within [today, until] whose families weren't told yet. */
    @Query("""
            select i from Invoice i
            where i.status in ('ISSUED', 'PARTIAL') and i.dueDate between :today and :until
              and i.carriedToId is null and i.amountDue > i.paidAmount and i.dueSoonAt is null
            order by i.id
            """)
    List<Invoice> findDueSoon(LocalDate today, LocalDate until);

    /** What families see: issued invoices of the student, newest first. */
    @Query("""
            select i from Invoice i where i.student.id = :studentId and i.status not in ('DRAFT', 'VOID')
            order by i.period desc
            """)
    List<Invoice> findVisibleToFamily(String studentId);

    List<Invoice> findByIdIn(Collection<String> ids);

    /** AD-11: students who still owe on their newest invoice (the same rule as the debts report). */
    @Query("""
            select distinct i.student.id from Invoice i
            where i.status in ('ISSUED', 'PARTIAL', 'OVERDUE') and i.carriedToId is null and i.amountDue > i.paidAmount
            """)
    List<String> findStudentIdsOwing();
}
