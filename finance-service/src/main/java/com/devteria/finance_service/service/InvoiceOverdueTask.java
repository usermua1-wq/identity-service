package com.devteria.finance_service.service;

import com.devteria.finance_service.entity.Invoice;
import com.devteria.finance_service.enums.InvoiceStatus;
import com.devteria.finance_service.identity.IdentityClient;
import com.devteria.finance_service.identity.IdentityData.Directory;
import com.devteria.finance_service.outbox.Outbox;
import com.devteria.finance_service.repository.InvoiceRepository;
import com.devteria.finance_service.service.Snapshots.InvoiceSnapshot;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;

/**
 * AD-10 reminders (in the web only): the daily job calls run() and remindDueSoon(); InvoiceService calls remind() for
 * the bulk reminder.
 */
@Component
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class InvoiceOverdueTask {
    InvoiceRepository invoiceRepository;
    IdentityClient identity;
    Outbox outbox;
    RowLocks rowLocks;
    TransactionTemplate transaction;
    Clock clock;

    /**
     * PH-11: families of open invoices due within the FEE_REMINDER_DAYS setting are told once that the due date is
     * near (0 turns it off).
     */
    public int remindDueSoon() {
        int days = identity.settings().reminderDays();
        if (days <= 0) {
            return 0;
        }
        Directory names = identity.directory();
        return transaction.execute(tx -> {
            LocalDate today = LocalDate.now(clock);
            int told = 0;
            for (Invoice invoice : invoiceRepository.findDueSoon(today, today.plusDays(days))) {
                rowLocks.refresh(invoice);
                if (!stillOwed(invoice) || invoice.getDueSoonAt() != null) {
                    continue;
                }
                told++;
                invoice.setDueSoonAt(clock.instant());
                invoiceRepository.save(invoice);
                outbox.notifyFamilies(invoice.getStudentId(), Outbox.Alert.PAYMENT_DUE_SOON,
                        "Sắp đến hạn học phí: " + names.student(invoice.getStudentId()).fullName(),
                        "Phiếu %s tháng %s còn %s, hạn đóng %s.".formatted(invoice.getCode(),
                                InvoiceGenerator.label(YearMonth.parse(invoice.getPeriod())),
                                InvoiceService.money(invoice.remaining()),
                                InvoiceService.formatDate(invoice.getDueDate())),
                        invoice.getId());
            }
            return told;
        });
    }

    /** Invoices past their due date with money left become OVERDUE, and their families are reminded once. */
    public int run() {
        Directory names = identity.directory();
        return transaction.execute(tx -> {
            int marked = 0;
            for (Invoice invoice : invoiceRepository.findNewlyOverdue(LocalDate.now(clock))) {
                rowLocks.refresh(invoice);
                if (!stillOwed(invoice)) {
                    continue;
                }
                marked++;
                InvoiceSnapshot before = InvoiceSnapshot.of(invoice);
                invoice.setStatus(InvoiceStatus.OVERDUE);
                invoiceRepository.save(invoice);
                outbox.audit(Outbox.Action.UPDATE, Outbox.INVOICES_TABLE, invoice.getId(), before,
                        InvoiceSnapshot.of(invoice));
                remind(invoice, names);
            }
            return marked;
        });
    }

    /** Checked again once locked: a payment may have come in since the list was read. */
    private static boolean stillOwed(Invoice invoice) {
        return (invoice.getStatus() == InvoiceStatus.ISSUED || invoice.getStatus() == InvoiceStatus.PARTIAL)
                && invoice.getCarriedToId() == null && invoice.remaining() > 0;
    }

    /** In the caller's transaction, which has locked the invoice. */
    void remind(Invoice invoice, Directory names) {
        InvoiceSnapshot before = InvoiceSnapshot.of(invoice);
        invoice.setRemindedAt(clock.instant());
        invoiceRepository.save(invoice);
        outbox.notifyFamilies(invoice.getStudentId(), Outbox.Alert.PAYMENT_REMINDER,
                "Nhắc đóng học phí: " + names.student(invoice.getStudentId()).fullName(),
                "Phiếu %s tháng %s còn %s chưa đóng (hạn %s).".formatted(invoice.getCode(),
                        InvoiceGenerator.label(YearMonth.parse(invoice.getPeriod())),
                        InvoiceService.money(invoice.remaining()), InvoiceService.formatDate(invoice.getDueDate())),
                invoice.getId());
        outbox.audit(Outbox.Action.REMIND, Outbox.INVOICES_TABLE, invoice.getId(), before, InvoiceSnapshot.of(invoice));
    }
}
