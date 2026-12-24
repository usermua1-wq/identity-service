package com.devteria.identity_service.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.List;

/**
 * AD-13 backups (app.backup.*): a mysqldump of this service's database and finance-service's, on demand (downloaded by the Admin) and nightly.
 * Restoring is by hand: {@code mysql -u root -p < backup-....sql}; the file
 * names the databases itself.
 *
 * @param mysqldump  the mysqldump program (full path if it isn't on PATH)
 * @param directory  where backup files are kept on the server
 * @param keep       how many of the newest files to keep; older ones are deleted after each backup
 * @param alsoDatabases other databases on the same MySQL server to put in the same file, taken at the same moment
 * @param cron       when the nightly backup runs; "-" turns it off
 */
@ConfigurationProperties(prefix = "app.backup")
public record AppBackupProperties(
        @DefaultValue("mysqldump") String mysqldump,
        @DefaultValue("backups") String directory,
        @DefaultValue("7") int keep,
        @DefaultValue("finance_service") List<String> alsoDatabases,
        @DefaultValue("0 30 0 * * *") String cron) {
}
