package com.devteria.log_service.sql;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

class SqlFormatterTest {

    /** Renders each param as its name in angle brackets, so the tests show where values land. */
    private static SqlFormatter.Result format(String sql, String... values) {
        return SqlFormatter.format(sql, (i, name) -> i < values.length ? values[i] : "<" + name + ">");
    }

    @Test
    void hibernateSelectWithWhere() {
        var r = format("select u1_0.id,u1_0.username from users u1_0 where u1_0.username=? and u1_0.status<>?",
                "'admin'", "'LOCKED'");
        assertThat(r.pretty()).isEqualTo("""
                SELECT
                    u1_0.id,
                    u1_0.username
                FROM users u1_0
                WHERE u1_0.username = 'admin'  --[username]
                    AND u1_0.status <> 'LOCKED'  --[status]""");
        assertThat(r.paramNames()).containsExactly("username", "status");
        assertThat(r.statementType()).isEqualTo("SELECT");
        assertThat(r.tables()).containsExactly("users");
    }

    @Test
    void insertPutsOneValuePerLineNamedByColumn() {
        var r = format("insert into users (created_at,email,id) values (?,?,?)",
                "'2026-12-21 08:00:00'", "NULL", "'u-1'");
        assertThat(r.pretty()).isEqualTo("""
                INSERT INTO users (
                    created_at,
                    email,
                    id
                )
                VALUES (
                    '2026-12-21 08:00:00',  --[created_at]
                    NULL,  --[email]
                    'u-1'  --[id]
                )""");
        assertThat(r.statementType()).isEqualTo("INSERT");
        assertThat(r.tables()).containsExactly("users");
    }

    @Test
    void updateNamesSetColumnsAndWhere() {
        var r = format("update users set failed_login_count=?,locked_until=? where id=?", "0", "NULL", "'u-1'");
        assertThat(r.pretty()).isEqualTo("""
                UPDATE users
                SET
                    failed_login_count = 0,  --[failed_login_count]
                    locked_until = NULL  --[locked_until]
                WHERE id = 'u-1'  --[id]""");
        assertThat(r.statementType()).isEqualTo("UPDATE");
    }

    @Test
    void deleteInListBetweenAndMysqlLimit() {
        var r = format("delete from sessions where status in (?,?) and session_date between ? and ? limit ?,?");
        assertThat(r.paramNames()).containsExactly("status", "status", "session_date", "session_date", "offset",
                "limit");
        assertThat(r.pretty()).isEqualTo("""
                DELETE FROM sessions
                WHERE status IN (<status>, <status>)  --[status]
                    AND session_date BETWEEN <session_date> AND <session_date>  --[session_date]
                LIMIT <offset>, <limit>  --[offset, limit]""");
    }

    @Test
    void functionsJoinsOrderAndOffset() {
        var r = format("select s1_0.id from students s1_0 left join schools s2_0 on s2_0.id=s1_0.school_id "
                + "where lower(s1_0.full_name) like lower(?) escape '\\\\' order by s1_0.code desc offset ? rows "
                + "fetch first ? rows only");
        assertThat(r.paramNames()).containsExactly("full_name", "offset", "limit");
        assertThat(r.pretty()).isEqualTo("""
                SELECT
                    s1_0.id
                FROM students s1_0
                LEFT JOIN schools s2_0
                    ON s2_0.id = s1_0.school_id
                WHERE LOWER(s1_0.full_name) LIKE LOWER(<full_name>) ESCAPE '\\\\'  --[full_name]
                ORDER BY s1_0.code DESC
                OFFSET <offset> ROWS  --[offset]
                FETCH FIRST <limit> ROWS ONLY  --[limit]""");
        assertThat(r.tables()).containsExactly("students", "schools");
    }

    @Test
    void subqueryIsIndented() {
        var r = format("select c1_0.id from classes c1_0 where c1_0.id in (select e1_0.class_id from enrollments e1_0 "
                + "where e1_0.student_id=?) and c1_0.closed=?");
        assertThat(r.paramNames()).containsExactly("student_id", "closed");
        assertThat(r.pretty()).isEqualTo("""
                SELECT
                    c1_0.id
                FROM classes c1_0
                WHERE c1_0.id IN (
                    SELECT
                        e1_0.class_id
                    FROM enrollments e1_0
                    WHERE e1_0.student_id = <student_id>  --[student_id]
                )
                    AND c1_0.closed = <closed>  --[closed]""");
        assertThat(r.tables()).containsExactly("classes", "enrollments");
    }

    @Test
    void parenthesisedOrGroupsPutOneConditionPerLine() {
        var r = format("select count(s1_0.id) from students s1_0 where (lower(s1_0.full_name) like ? escape '' "
                + "or s1_0.parent_phone like ? escape '') and s1_0.level_id in (?, ?) and (s1_0.a between ? and ?)",
                "'%an%'", "'%an%'", "1", "2", "3", "4");
        assertThat(r.pretty()).isEqualTo("""
                SELECT
                    COUNT(s1_0.id)
                FROM students s1_0
                WHERE (
                        LOWER(s1_0.full_name) LIKE '%an%' ESCAPE ''  --[full_name]
                        OR s1_0.parent_phone LIKE '%an%' ESCAPE ''  --[parent_phone]
                    )
                    AND s1_0.level_id IN (1, 2)  --[level_id]
                    AND (s1_0.a BETWEEN 3 AND 4)  --[a]""");
    }

    @Test
    void questionMarksInsideStringsAreNotParams() {
        var r = format("select count(*) from messages m where m.body = 'why?' and m.id = ?");
        assertThat(r.paramNames()).containsExactly("id");
        assertThat(r.pretty()).contains("COUNT(*)").contains("m.body = 'why?'").contains("m.id = <id>  --[id]");
    }

    @Test
    void reversedComparisonAndUnknownPosition() {
        assertThat(format("select * from t where ? = t.code").paramNames()).containsExactly("code");
        assertThat(format("select case when a = 1 then ? else ? end from t").paramNames())
                .containsExactly("param1", "param2");
    }

    @Test
    void otherStatementsAndTables() {
        assertThat(format("alter table users add column phone varchar(20)").statementType()).isEqualTo("OTHER");
        assertThat(format("select 1 from t for update").tables()).containsExactly("t");
        assertThat(List.of(format("").pretty())).containsExactly("");
    }
}
