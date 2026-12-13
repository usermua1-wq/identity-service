package com.devteria.identity_service.configuration;

import com.devteria.identity_service.entity.School;
import com.devteria.identity_service.repository.SchoolRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

/**
 * Students used to have a free-text "school" column; now they point to a School from the catalog (2026-12-13).
 * For every student without school_id this creates the School named by the old text (once per name, ignoring case)
 * and links it, then lets the old column be null so new students can be saved. The old column and its text are
 * kept. Does nothing on a database that never had the old column, such as the tests' H2.
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class SchoolBackfill implements ApplicationRunner {
    private static final String OLD_COLUMN = "school";

    @Autowired
    DataSource dataSource;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    SchoolRepository schoolRepository;

    @Override
    @Transactional
    public void run(ApplicationArguments args) throws SQLException {
        if (!oldColumnExists()) {
            return;
        }
        List<String[]> rows = jdbcTemplate.query(
                "select id, " + OLD_COLUMN + " from students where school_id is null",
                (rs, i) -> new String[]{rs.getString(1), rs.getString(2)});
        int linked = 0;
        for (String[] row : rows) {
            String name = row[1] == null ? "" : row[1].trim();
            if (name.isEmpty()) {
                continue;
            }
            School school = schoolRepository.findFirstByNameIgnoreCase(name)
                    .orElseGet(() -> schoolRepository.saveAndFlush(School.builder().name(name).build()));
            linked += jdbcTemplate.update("update students set school_id = ? where id = ?", school.getId(), row[0]);
        }
        // New students no longer write the old column, so it must accept null.
        jdbcTemplate.execute("alter table students modify " + OLD_COLUMN + " varchar(255) null");
        if (linked > 0) {
            log.info("Linked {} students to schools from the old free-text school column", linked);
        }
    }

    private boolean oldColumnExists() throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            for (String table : List.of("students", "STUDENTS")) {
                for (String column : List.of(OLD_COLUMN, OLD_COLUMN.toUpperCase())) {
                    try (ResultSet rs = connection.getMetaData().getColumns(connection.getCatalog(), null, table, column)) {
                        if (rs.next()) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }
}
