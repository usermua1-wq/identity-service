package com.devteria.identity_service.configuration;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

/**
 * Subject names used to be unique on their own; since 2026-12-13 they are unique per school stage (name + grade),
 * so "Ngữ văn" can exist for THCS and for THPT. Hibernate's ddl-auto update adds the new key but never drops the
 * old one, so this drops any unique index on subjects that covers only the name column. MySQL/MariaDB only; the
 * tests' H2 database is created fresh and has no old index.
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class SubjectNameIndexFix implements ApplicationRunner {
    @Autowired
    DataSource dataSource;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Override
    public void run(ApplicationArguments args) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            String product = connection.getMetaData().getDatabaseProductName().toLowerCase();
            if (!product.contains("mysql") && !product.contains("mariadb")) {
                return;
            }
        }
        List<String> indexes = jdbcTemplate.queryForList("""
                select index_name from information_schema.statistics
                where table_schema = database() and table_name = 'subjects' and non_unique = 0
                  and index_name <> 'PRIMARY'
                group by index_name
                having count(*) = 1 and max(column_name) = 'name'""", String.class);
        for (String index : indexes) {
            jdbcTemplate.execute("alter table subjects drop index `" + index.replace("`", "") + "`");
            log.info("Dropped the old unique index {} on subjects.name (names are now unique per grade)", index);
        }
    }
}
