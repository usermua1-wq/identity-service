package com.devteria.finance_service.repository;

import com.devteria.finance_service.entity.InvoiceLine;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;

public interface InvoiceLineRepository extends JpaRepository<InvoiceLine, String> {
    /** What was already billed for these enrollments for that month, on invoices not voided (not counting MANUAL lines). */
    @Query("""
            select l from InvoiceLine l
            where l.enrollmentId in :enrollmentIds and l.period = :period and l.kind <> 'MANUAL'
              and l.invoice.status <> 'VOID'
            """)
    List<InvoiceLine> findBilled(Collection<String> enrollmentIds, String period);

    /** AD-12: billed amounts (after discounts) per class for the month, on issued invoices. Rows of (classId, sum). */
    @Query("""
            select l.classId, sum(l.amount - l.discount)
            from InvoiceLine l
            where l.period = :period and l.classId is not null and l.invoice.status not in ('DRAFT', 'VOID')
            group by l.classId
            """)
    List<Object[]> sumBilledByClass(String period);
}
