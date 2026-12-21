package com.devteria.identity_service.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * AD-13 backups (app.backup.*): a mysqldump of the whole database, on demand (downloaded by the Admin) and nightly.
 * Restoring is by hand: {@code mysql -u root -p identity_service < backup-....sql}.
 *
 * @param mysqldump  the mysqldump program (full path if it isn't on PATH)
 * @param directory  where backup files are kept on the server
 * @param keep       how many of the newest files to keep; older ones are deleted after each backup
 * @param cron       when the nightly backup runs; "-" turns it off
 */
@ConfigurationProperties(prefix = "app.backup")
public record AppBackupProperties(
        @DefaultValue("mysqldump") String mysqldump,
        @DefaultValue("backups") String directory,
        @DefaultValue("7") int keep,
        @DefaultValue("0 30 0 * * *") String cron) {
}
