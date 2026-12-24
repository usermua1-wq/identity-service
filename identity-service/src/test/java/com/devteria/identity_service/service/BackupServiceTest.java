package com.devteria.identity_service.service;

import com.devteria.identity_service.configuration.AppBackupProperties;
import com.devteria.identity_service.exception.AppException;
import com.devteria.identity_service.exception.ErrorCode;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

/** AD-13: the database is read from spring.datasource.url; only file names the service makes can be downloaded. */
class BackupServiceTest {
    final BackupService service = new BackupService(new AppBackupProperties("mysqldump", "target/bk", 7, List.of("finance_service"), "-"),
            mock(AuditService.class), Clock.systemUTC());

    @Test
    void parsesMysqlUrl() {
        ReflectionTestUtils.setField(service, "url", "jdbc:mysql://db.local:3307/identity_service?useSSL=false");
        assertThat(service.database()).isEqualTo(new BackupService.Database("db.local", 3307, "identity_service"));
        ReflectionTestUtils.setField(service, "url", "jdbc:mysql://localhost/center");
        assertThat(service.database()).isEqualTo(new BackupService.Database("localhost", 3306, "center"));
        ReflectionTestUtils.setField(service, "url", "jdbc:h2:mem:test");
        assertThatThrownBy(service::database).isInstanceOf(AppException.class);
    }

    @Test
    void refusesOtherFileNames() {
        for (String name : new String[]{"../application.yaml", "backup-2026.sql", "x.sql", null}) {
            assertThatThrownBy(() -> service.file(name))
                    .isInstanceOfSatisfying(AppException.class,
                            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.BACKUP_NOT_FOUND));
        }
    }
}
