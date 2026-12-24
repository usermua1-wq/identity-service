package com.devteria.finance_service;

import com.devteria.finance_service.configuration.LegacyImport;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * ConcurrentWritesTest on a real MySQL, in a database that Flyway builds and Hibernate validates, and the copy of the
 * old fee data out of a database built by the identity service's own migrations. Both are dropped at the end. Needs a
 * MySQL on localhost:3306 (or TEST_MYSQL_HOST); skipped unless TEST_MYSQL_USERNAME and TEST_MYSQL_PASSWORD are set.
 */
@EnabledIfEnvironmentVariable(named = "TEST_MYSQL_USERNAME", matches = ".+")
@DirtiesContext
@DisplayName("Migrations, concurrent writes and the old fee data on MySQL")
class FinanceMySqlTest extends ConcurrentWritesTest {
    private static final String DATABASE = "finance_test_" + System.currentTimeMillis();
    private static final String OLD = DATABASE + "_old";

    @Autowired Flyway flyway;
    @Autowired JdbcTemplate jdbc;

    @DynamicPropertySource
    static void mysql(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> url(DATABASE));
        registry.add("spring.datasource.driver-class-name", () -> "com.mysql.cj.jdbc.Driver");
        registry.add("spring.datasource.username", FinanceMySqlTest::user);
        registry.add("spring.datasource.password", FinanceMySqlTest::password);
        registry.add("spring.datasource.hikari.transaction-isolation", () -> "TRANSACTION_READ_COMMITTED");
        registry.add("spring.datasource.hikari.connection-init-sql", () -> "SET SESSION innodb_lock_wait_timeout = 10");
        registry.add("spring.flyway.enabled", () -> true);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("spring.jpa.properties.hibernate.dialect", () -> "org.hibernate.dialect.MySQLDialect");
        registry.add("spring.jpa.properties.hibernate.globally_quoted_identifiers", () -> false);
    }

    @AfterEach
    @BeforeEach
    void reset() throws Exception {
        for (String table : new String[]{"legacy_import", "payments", "invoice_lines", "invoices", "fee_plans"}) {
            jdbc.update("delete from " + table);
        }
        sql("drop database if exists " + OLD);
    }

    @AfterAll
    static void dropDatabases() throws Exception {
        sql("drop database if exists " + DATABASE);
        sql("drop database if exists " + OLD);
    }

    @Test
    @DisplayName("An empty database is built by the migrations alone and matches the entities")
    void migrations() {
        assertThat(flyway.info().pending()).isEmpty();
    }

    @Test
    @DisplayName("The old fee data is copied once, every row and amount, and the old tables stay as they were")
    void copiesOnce() {
        oldData();
        importer().afterPropertiesSet();

        Map<String, Object> result = jdbc.queryForMap("select * from legacy_import");
        assertThat(result).containsEntry("fee_plans", 1L).containsEntry("invoices", 2L)
                .containsEntry("invoice_lines", 2L).containsEntry("payments", 1L)
                .containsEntry("amount_due", 1_500_000L).containsEntry("amount_paid", 400_000L);
        assertThat(jdbc.queryForList("select class_id from invoice_lines order by sort_order", String.class))
                .containsExactly("c1", null);
        assertThat(invoiceRepository.findById("i1").orElseThrow().remaining()).isEqualTo(600_000);
        assertThat(count(OLD + ".invoices")).isEqualTo(2);

        // The next start copies nothing, whatever the old tables hold.
        jdbc.update("update " + OLD + ".invoices set paid_amount = 0");
        importer().afterPropertiesSet();
        assertThat(count("invoices")).isEqualTo(2);
        assertThat(invoiceRepository.findById("i1").orElseThrow().getPaidAmount()).isEqualTo(400_000);
    }

    @Test
    @DisplayName("When old and copied amounts differ, the copy is undone and the service does not start")
    void differenceUndoesEverything() {
        oldData();
        jdbc.execute("create trigger spoil before insert on payments for each row set new.amount = new.amount - 1");
        try {
            assertThatThrownBy(() -> importer().afterPropertiesSet()).isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("payments");
        } finally {
            jdbc.execute("drop trigger spoil");
        }
        for (String table : new String[]{"legacy_import", "fee_plans", "invoices", "invoice_lines", "payments"}) {
            assertThat(count(table)).as(table).isZero();
        }
    }

    @Test
    @DisplayName("Old data that was never copied, and new invoices here already: the service does not start")
    void neverMixes() {
        oldData();
        jdbc.update("insert into fee_plans (id, class_id, type, unit_price, effective_from) values ('new', 'c9', 'MONTHLY', 1, '2027-01-01')");
        assertThatThrownBy(() -> importer().afterPropertiesSet()).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("never copied");
        assertThat(count("legacy_import")).isZero();
        assertThat(count("invoices")).isZero();
    }

    @Test
    @DisplayName("No old database: nothing to copy, and it is looked for again next time")
    void noOldDatabase() {
        importer().afterPropertiesSet();
        assertThat(count("legacy_import")).isZero();
    }

    private LegacyImport importer() {
        return new LegacyImport(jdbc, transactionTemplate, OLD);
    }

    /** The identity service's tables as they were before the split, with a little data. */
    private void oldData() {
        Flyway.configure().dataSource(url(OLD), user(), password())
                .locations("filesystem:../identity-service/src/main/resources/db/migration").target("2").load().migrate();
        jdbc.execute((org.springframework.jdbc.core.ConnectionCallback<Void>) connection -> {
            try (Statement s = connection.createStatement()) {
                s.execute("set foreign_key_checks = 0");
                s.execute("insert into " + OLD + ".enrollments (id, class_id, student_id, status, joined_at, discount_percent)"
                        + " values ('e1', 'c1', 's1', 'ACTIVE', '2026-12-01', 0)");
                s.execute("insert into " + OLD + ".fee_plans (id, class_id, type, unit_price, effective_from)"
                        + " values ('f1', 'c1', 'MONTHLY', 1000000, '2026-12-01')");
                s.execute("insert into " + OLD + ".invoices (id, code, student_id, period, total, discount, previous_debt,"
                        + " amount_due, paid_amount, status) values"
                        + " ('i1', 'PT00001', 's1', '2026-12', 1000000, 0, 0, 1000000, 400000, 'PARTIAL'),"
                        + " ('i2', 'PT00002', 's2', '2026-12', 500000, 0, 0, 500000, 0, 'VOID')");
                s.execute("insert into " + OLD + ".invoice_lines (id, invoice_id, enrollment_id, kind, period, description,"
                        + " billable_sessions, planned_sessions, unit_price, discount_percent, amount, discount, sort_order)"
                        + " values ('l1', 'i1', 'e1', 'CHARGE', '2026-12', 'Toán', 13, 13, 1000000, 0, 1000000, 0, 0),"
                        + " ('l2', 'i2', null, 'MANUAL', '2026-12', 'Sách', 0, 0, 0, 0, 500000, 0, 1)");
                s.execute("insert into " + OLD + ".payments (id, code, invoice_id, amount, method, paid_at, received_by)"
                        + " values ('p1', 'BL00001', 'i1', 400000, 'CASH', '2026-12-05 10:00:00', 'u1')");
                s.execute("set foreign_key_checks = 1");
            }
            return null;
        });
    }

    private long count(String table) {
        return jdbc.queryForObject("select count(*) from " + table, Long.class);
    }

    private static void sql(String statement) throws Exception {
        try (Connection connection = DriverManager.getConnection(url(""), user(), password());
             Statement s = connection.createStatement()) {
            s.execute(statement);
        }
    }

    private static String url(String database) {
        return "jdbc:mysql://" + System.getenv().getOrDefault("TEST_MYSQL_HOST", "localhost:3306") + "/" + database
                + (database.isEmpty() ? "" : "?createDatabaseIfNotExist=true");
    }

    private static String user() {
        return System.getenv("TEST_MYSQL_USERNAME");
    }

    private static String password() {
        return System.getenv("TEST_MYSQL_PASSWORD");
    }
}
