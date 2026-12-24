package com.devteria.identity_service.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Defaults of the fee parameters on the Admin's Settings screen (app.fees.* in application.yaml). finance-service asks
 * for the current values; the rest of the fee settings are in its own application.yaml.
 *
 * @param invoiceDay   the day of the month DRAFT invoices are made
 * @param dueDays      days from issuing an invoice to its due date
 * @param reminderDays families are reminded this many days before the due date (0: off)
 */
@ConfigurationProperties(prefix = "app.fees")
public record AppFeeProperties(
        @DefaultValue("1") int invoiceDay,
        @DefaultValue("10") int dueDays,
        @DefaultValue("3") int reminderDays) {
}
