package com.devteria.finance_service.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Phase 4 fee settings (app.fees.* in application.yaml). The day invoices are made, the days until they are due and
 * the days of the reminder are on the Admin's Settings screen, so the identity service has them (IdentityClient.settings).
 *
 * @param generateCron AD-10: when the invoice job runs (default 02:00 daily; it makes drafts on the invoice day); "-" turns it off
 * @param overdueCron  when invoices past their due date become OVERDUE and families are reminded; "-" turns it off
 * @param roundTo      amounts are rounded to this many đồng (1.000 đ)
 * @param bankName     PH-08: transfer details shown to families
 * @param bankAccount  account number
 * @param bankHolder   account holder
 * @param transferNote what to write in the transfer; {code} is the invoice code, {student} the student code
 */
@ConfigurationProperties(prefix = "app.fees")
public record AppFeeProperties(
        @DefaultValue("0 0 2 * * *") String generateCron,
        @DefaultValue("0 30 7 * * *") String overdueCron,
        @DefaultValue("1000") long roundTo,
        @DefaultValue("") String bankName,
        @DefaultValue("") String bankAccount,
        @DefaultValue("") String bankHolder,
        @DefaultValue("HP {code} {student}") String transferNote) {
}
