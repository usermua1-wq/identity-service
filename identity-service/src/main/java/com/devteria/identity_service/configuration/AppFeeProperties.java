package com.devteria.identity_service.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Phase 4 fee settings (app.fees.* in application.yaml).
 *
 * @param generateCron  AD-10: when the invoice job runs (default 02:00 daily; it makes drafts on invoiceDay); "-" turns it off
 * @param overdueCron   when invoices past their due date become OVERDUE and families are reminded; "-" turns it off
 * @param invoiceDay    the day of the month DRAFT invoices are made (the job runs daily and checks it)
 * @param dueDays       days from issuing an invoice to its due date
 * @param reminderDays  families are reminded this many days before the due date (0: off)
 * @param roundTo       amounts are rounded to this many đồng (1.000 đ)
 * @param bankName      PH-08: transfer details shown to families
 * @param bankAccount   account number
 * @param bankHolder    account holder
 * @param transferNote  what to write in the transfer; {code} is the invoice code, {student} the student code
 */
@ConfigurationProperties(prefix = "app.fees")
public record AppFeeProperties(
        @DefaultValue("0 0 2 * * *") String generateCron,
        @DefaultValue("0 30 7 * * *") String overdueCron,
        @DefaultValue("1") int invoiceDay,
        @DefaultValue("10") int dueDays,
        @DefaultValue("3") int reminderDays,
        @DefaultValue("1000") long roundTo,
        @DefaultValue("") String bankName,
        @DefaultValue("") String bankAccount,
        @DefaultValue("") String bankHolder,
        @DefaultValue("HP {code} {student}") String transferNote) {
}
