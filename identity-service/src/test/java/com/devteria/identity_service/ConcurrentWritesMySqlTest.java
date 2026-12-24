package com.devteria.identity_service;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The same tests on a real MySQL, in a database of their own that Flyway builds from nothing and Hibernate then
 * validates; it is dropped at the end. Needs a MySQL on localhost:3306 (or TEST_MYSQL_HOST) and is skipped unless
 * TEST_MYSQL_USERNAME and TEST_MYSQL_PASSWORD are set.
 */
@EnabledIfEnvironmentVariable(named = "TEST_MYSQL_USERNAME", matches = ".+")
@DirtiesContext
@DisplayName("Migrations and concurrent writes on MySQL")
class ConcurrentWritesMySqlTest extends ConcurrentWritesTest {
    private static final String DATABASE = "identity_test_" + System.currentTimeMillis();

    @Autowired Flyway flyway;

    @DynamicPropertySource
    static void mysql(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> server() + DATABASE + "?createDatabaseIfNotExist=true");
        registry.add("spring.datasource.driver-class-name", () -> "com.mysql.cj.jdbc.Driver");
        registry.add("spring.datasource.username", () -> System.getenv("TEST_MYSQL_USERNAME"));
        registry.add("spring.datasource.password", () -> System.getenv("TEST_MYSQL_PASSWORD"));
        registry.add("spring.datasource.hikari.transaction-isolation",
                () -> System.getProperty("test.isolation", "TRANSACTION_READ_COMMITTED"));
        registry.add("spring.datasource.hikari.connection-init-sql", () -> "SET SESSION innodb_lock_wait_timeout = 10");
        registry.add("spring.flyway.enabled", () -> true);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("spring.jpa.properties.hibernate.dialect", () -> "org.hibernate.dialect.MySQLDialect");
        registry.add("spring.jpa.properties.hibernate.globally_quoted_identifiers", () -> false);
    }

    @AfterAll
    static void dropDatabase() throws Exception {
        try (Connection connection = DriverManager.getConnection(server(), System.getenv("TEST_MYSQL_USERNAME"),
                System.getenv("TEST_MYSQL_PASSWORD")); Statement statement = connection.createStatement()) {
            statement.execute("drop database if exists " + DATABASE);
        }
    }

    @Test
    @DisplayName("An empty database is built by the migrations alone and matches the entities")
    void migrations() {
        assertThat(flyway.info().pending()).isEmpty();
        assertThat(Arrays.stream(flyway.info().applied()).map(m -> m.getVersion().getVersion())).startsWith("1", "2", "3");
    }

    private static String server() {
        return "jdbc:mysql://" + System.getenv().getOrDefault("TEST_MYSQL_HOST", "localhost:3306") + "/";
    }
}
