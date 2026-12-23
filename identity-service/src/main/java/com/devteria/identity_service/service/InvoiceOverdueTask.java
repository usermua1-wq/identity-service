package com.devteria.identity_service.service;

import com.devteria.identity_service.entity.Invoice;
import com.devteria.identity_service.enums.AuditAction;
import com.devteria.identity_service.enums.InvoiceStatus;
import com.devteria.identity_service.enums.NotificationType;
import com.devteria.identity_service.enums.SettingKey;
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
    RowLocks rowLocks;
    SettingsService settingsService;
    Clock clock;

    /**
     * PH-11: families of open invoices due within the FEE_REMINDER_DAYS setting are told once that the due date is
     * near (0 turns it off).
     */
    @Transactional
    public int remindDueSoon() {
        int days = settingsService.get(SettingKey.FEE_REMINDER_DAYS);
        if (days <= 0) {
            return 0;
        }
        LocalDate today = LocalDate.now(clock);
        List<Invoice> due = invoiceRepository.findDueSoon(today, today.plusDays(days));
        int told = 0;
        for (Invoice invoice : due) {
            rowLocks.refresh(invoice);
            if (!stillOwed(invoice) || invoice.getDueSoonAt() != null) {
                continue;
            }
            told++;
            invoice.setDueSoonAt(clock.instant());
            invoiceRepository.save(invoice);
            notificationService.notifyFamilies(invoice.getStudent().getId(), NotificationType.PAYMENT_DUE_SOON,
                    "Sắp đến hạn học phí: " + invoice.getStudent().getFullName(),
                    "Phiếu %s tháng %s còn %s, hạn đóng %s.".formatted(invoice.getCode(),
                            InvoiceGenerator.label(YearMonth.parse(invoice.getPeriod())),
                            InvoiceService.money(invoice.remaining()), Schedules.formatDate(invoice.getDueDate())),
                    null, invoice.getId());
        }
        return told;
    }

    /** Invoices past their due date with money left become OVERDUE, and their families are reminded once. */
    @Transactional
    public int run() {
        List<Invoice> overdue = invoiceRepository.findNewlyOverdue(LocalDate.now(clock));
        int marked = 0;
        for (Invoice invoice : overdue) {
            rowLocks.refresh(invoice);
            if (!stillOwed(invoice)) {
                continue;
            }
            marked++;
            InvoiceSnapshot before = InvoiceSnapshot.of(invoice);
            invoice.setStatus(InvoiceStatus.OVERDUE);
            invoiceRepository.save(invoice);
            auditService.record(AuditAction.UPDATE, AuditService.INVOICES_TABLE, invoice.getId(), before,
                    InvoiceSnapshot.of(invoice));
            remind(invoice);
        }
        return marked;
    }

    /** Checked again once locked: a payment may have come in since the list was read. */
    private static boolean stillOwed(Invoice invoice) {
        return (invoice.getStatus() == InvoiceStatus.ISSUED || invoice.getStatus() == InvoiceStatus.PARTIAL)
                && invoice.getCarriedToId() == null && invoice.remaining() > 0;
    }

    /** The caller has locked the invoice. */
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
