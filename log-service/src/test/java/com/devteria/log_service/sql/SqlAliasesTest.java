package com.devteria.log_service.sql;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SqlAliasesTest {

    /** The formatted statement without its --[param] notes and line breaks. */
    private static String oneLine(String sql) {
        return SqlFormatter.format(sql, (index, name) -> "?").pretty()
                .replaceAll("  --\\[.*?]", "").replaceAll("\\s+", " ").replace("( ", "(").replace(" )", ")");
    }

    @Test
    void oneTableNeedsNoPrefix() {
        assertThat(oneLine("select u1_0.id,u1_0.year from users u1_0 where lower(u1_0.username) like ?"))
                .isEqualTo("SELECT id, users.year FROM users WHERE LOWER(username) LIKE ?");
    }

    @Test
    void joinsUseTableNamesAndNumberARepeatedTable() {
        assertThat(oneLine("select c1_0.id,u1_0.full_name,u2_0.full_name from classes c1_0 "
                + "left join users u1_0 on u1_0.id=c1_0.teacher_id join users u2_0 on u2_0.id=c1_0.created_by"))
                .isEqualTo("SELECT classes.id, users.full_name, users_2.full_name FROM classes "
                        + "LEFT JOIN users ON users.id = classes.teacher_id "
                        + "JOIN users users_2 ON users_2.id = classes.created_by");
    }

    @Test
    void subqueryOnTheSameTableStaysCorrelated() {
        assertThat(oneLine("select e1_0.id from enrollments e1_0 where exists(select 1 from "
                + "enrollments e2_0 where e2_0.student_id=e1_0.student_id and e2_0.id<>e1_0.id)"))
                .contains("FROM enrollments WHERE")
                .contains("FROM enrollments enrollments_2 WHERE enrollments_2.student_id = enrollments.student_id "
                        + "AND enrollments_2.id <> enrollments.id)");
    }

    @Test
    void commaListsUpdateAndDelete() {
        assertThat(oneLine("select a1_0.id from rooms a1_0,levels l1_0 where a1_0.id=l1_0.id"))
                .isEqualTo("SELECT rooms.id FROM rooms, levels WHERE rooms.id = levels.id");
        assertThat(oneLine("update enrollments e1_0 set billable_from=e1_0.joined_at where e1_0.id=?"))
                .isEqualTo("UPDATE enrollments SET billable_from = joined_at WHERE id = ?");
        assertThat(oneLine("delete n1_0 from notifications n1_0 where n1_0.id=?"))
                .isEqualTo("DELETE notifications FROM notifications WHERE id = ?");
    }

    @Test
    void handWrittenAliasesAndDerivedTablesAreKept() {
        assertThat(oneLine("select u.id from users u")).isEqualTo("SELECT u.id FROM users u");
        assertThat(oneLine("select d1_0.n from (select count(u1_0.id) n from users u1_0) d1_0"))
                .isEqualTo("SELECT d1_0.n FROM (SELECT COUNT(users.id) n FROM users) d1_0");
    }
}
