package com.devteria.finance_service.service;

import com.devteria.finance_service.exception.AppException;
import com.devteria.finance_service.exception.ErrorCode;
import com.devteria.finance_service.identity.IdentityClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;

/**
 * AD-10: the invoice job runs daily and makes the month's DRAFT invoices on the INVOICE_DAY setting (AD-13: the day
 * can change without a restart); overdue marking and reminders every day. Both need the identity service: when it is
 * down (e.g. restarting) they try again every 10 minutes, for 2 hours, or that month's invoices would not be made.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class InvoiceJobs {
    static final Duration RETRY_AFTER = Duration.ofMinutes(10);
    static final int TRIES = 12;

    private final InvoiceGenerator invoiceGenerator;
    private final InvoiceOverdueTask overdueTask;
    private final IdentityClient identity;
    private final TaskScheduler taskScheduler;
    private final Clock clock;

    @Scheduled(cron = "${app.fees.generate-cron:0 0 2 * * *}")
    public void generateInvoices() {
        LocalDate today = LocalDate.now(clock);
        run("Making the invoices", TRIES, () -> {
            if (today.getDayOfMonth() != identity.settings().invoiceDay()) {
                return;
            }
            var result = invoiceGenerator.generate(YearMonth.from(today));
            log.info("Invoices for {}: {} created, {} updated, {} skipped, classes without a fee plan: {}",
                    result.period(), result.created(), result.updated(), result.skipped(), result.classesWithoutPlan());
        });
    }

    @Scheduled(cron = "${app.fees.overdue-cron:0 30 7 * * *}")
    public void markOverdue() {
        run("Marking overdue invoices", TRIES, () -> log.info("Overdue invoices: {}, due-soon reminders: {}",
                overdueTask.run(), overdueTask.remindDueSoon()));
    }

    void run(String what, int tries, Runnable job) {
        try {
            job.run();
        } catch (AppException e) {
            if (e.getErrorCode() != ErrorCode.IDENTITY_UNAVAILABLE || tries <= 1) {
                log.error("{} failed, giving up until the next run", what, e);
                return;
            }
            log.warn("{}: the identity service is unavailable, trying again in {}", what, RETRY_AFTER);
            taskScheduler.schedule(() -> run(what, tries - 1, job), Instant.now().plus(RETRY_AFTER));
        }
    }
}
