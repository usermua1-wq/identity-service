package com.devteria.identity_service.service;

import com.devteria.identity_service.enums.SettingKey;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;

/**
 * AD-10: the invoice job runs daily and makes the month's DRAFT invoices on the INVOICE_DAY setting (AD-13: the day
 * can change without a restart); overdue marking and reminders every day.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class InvoiceJobs {
    private final InvoiceGenerator invoiceGenerator;
    private final InvoiceOverdueTask overdueTask;
    private final SettingsService settingsService;
    private final Clock clock;

    @Scheduled(cron = "${app.fees.generate-cron:0 0 2 * * *}")
    public void generateInvoices() {
        if (LocalDate.now(clock).getDayOfMonth() != settingsService.get(SettingKey.INVOICE_DAY)) {
            return;
        }
        var result = invoiceGenerator.generate(YearMonth.now(clock));
        log.info("Invoices for {}: {} created, {} updated, {} skipped, classes without a fee plan: {}",
                result.period(), result.created(), result.updated(), result.skipped(), result.classesWithoutPlan());
    }

    @Scheduled(cron = "${app.fees.overdue-cron:0 30 7 * * *}")
    public void markOverdue() {
        log.info("Overdue invoices: {}, due-soon reminders: {}", overdueTask.run(), overdueTask.remindDueSoon());
    }
}
