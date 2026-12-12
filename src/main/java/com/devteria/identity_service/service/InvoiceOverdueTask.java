package com.devteria.identity_service.service;

import com.devteria.identity_service.entity.Invoice;
import com.devteria.identity_service.enums.AuditAction;
import com.devteria.identity_service.enums.InvoiceStatus;
import com.devteria.identity_service.enums.NotificationType;
import com.devteria.identity_service.repository.InvoiceRepository;
import com.devteria.identity_service.service.AuditSnapshots.InvoiceSnapshot;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/**
 * AD-10 reminders (in the web only). Not secured: the daily job calls run(); InvoiceService (ADMIN) calls
 * remind() for the bulk reminder.
 */
@Component
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class InvoiceOverdueTask {
    InvoiceRepository invoiceRepository;
    NotificationService notificationService;
    AuditService auditService;
    Clock clock;

    /** Invoices past their due date with money left become OVERDUE, and their families are reminded once. */
    @Transactional
    public int run() {
        List<Invoice> overdue = invoiceRepository.findNewlyOverdue(LocalDate.now(clock));
        for (Invoice invoice : overdue) {
            InvoiceSnapshot before = InvoiceSnapshot.of(invoice);
            invoice.setStatus(InvoiceStatus.OVERDUE);
            invoiceRepository.save(invoice);
            auditService.record(AuditAction.UPDATE, AuditService.INVOICES_TABLE, invoice.getId(), before,
                    InvoiceSnapshot.of(invoice));
            remind(invoice);
        }
        return overdue.size();
    }

    @Transactional
    public void remind(Invoice invoice) {
        InvoiceSnapshot before = InvoiceSnapshot.of(invoice);
        invoice.setRemindedAt(clock.instant());
        invoiceRepository.save(invoice);
        notificationService.notifyFamilies(invoice.getStudent().getId(), NotificationType.PAYMENT_REMINDER,
                "Nhắc đóng học phí: " + invoice.getStudent().getFullName(),
                "Phiếu %s tháng %s còn %s chưa đóng (hạn %s).".formatted(invoice.getCode(),
                        InvoiceGenerator.label(YearMonth.parse(invoice.getPeriod())),
                        InvoiceService.money(invoice.remaining()), Schedules.formatDate(invoice.getDueDate())),
                null, invoice.getId());
        auditService.record(AuditAction.REMIND, AuditService.INVOICES_TABLE, invoice.getId(), before,
                InvoiceSnapshot.of(invoice));
    }
}
