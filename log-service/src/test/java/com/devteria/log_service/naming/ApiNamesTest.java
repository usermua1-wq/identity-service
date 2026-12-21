package com.devteria.log_service.naming;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;

class ApiNamesTest {

    @ParameterizedTest(name = "{0} {1} → {2}")
    @CsvSource({
            // standard methods (AIP-131..135)
            "GET,    /admin/classes,                          admin.classes.list",
            "POST,   /admin/classes,                          admin.classes.create",
            "GET,    /admin/classes/{classId},                admin.classes.get",
            "PUT,    /admin/classes/{classId},                admin.classes.update",
            "DELETE, /admin/subjects/{id},                    admin.subjects.delete",
            // sub-collections
            "GET,    /admin/classes/{classId}/students,       admin.classes.students.list",
            "POST,   /admin/classes/{classId}/fee-plans,      admin.classes.feePlans.create",
            "DELETE, /admin/classes/{classId}/fee-plans/{planId}, admin.classes.feePlans.delete",
            "POST,   /teacher/classes/{classId}/homework,     teacher.classes.homework.create",
            "GET,    /admin/classes/{classId}/homework,       admin.classes.homework.list",
            // custom methods (AIP-136): the last segment is the verb
            "POST,   /admin/classes/{classId}/close,          admin.classes.close",
            "POST,   /admin/invoices/issue-all,               admin.invoices.issueAll",
            "POST,   /auth/login,                             auth.login",
            "POST,   /me/notifications/read-all,              me.notifications.readAll",
            // singular sub-resources
            "PUT,    /teacher/sessions/{sessionId}/attendance, teacher.sessions.attendance.update",
            "GET,    /me/notifications/unread-count,          me.notifications.unreadCount.get",
            "PUT,    /admin/absence-notices/{id}/makeup,      admin.absenceNotices.makeup.update",
            "GET,    /admin/timetable,                        admin.timetable.get",
            "GET,    /me,                                     me.get",
            "PUT,    /me,                                     me.update",
            "GET,    /queries,                                queries.list",
            "POST,   /queries,                                queries.create",
    })
    void namesFollowTheConvention(String method, String pattern, String expected) {
        assertThat(ApiNames.of(method, pattern, null)).isEqualTo(expected);
    }

    @Test
    void withoutAPatternIdsInThePathAreIgnored() {
        assertThat(ApiNames.of("GET", null, "/admin/classes/9f1c2b7e-1111-2222-3333-444455556666/students"))
                .isEqualTo("admin.classes.students.list");
        assertThat(ApiNames.of("POST", null, "/admin/invoices/42/issue")).isEqualTo("admin.invoices.issue");
        assertThat(ApiNames.of(null, null, null)).isNull();
    }

    @Test
    void areaIsTheFirstPart() {
        assertThat(ApiNames.area("admin.classes.close")).isEqualTo("admin");
        assertThat(ApiNames.area("auth")).isEqualTo("auth");
    }

    @Test
    void camelCase() {
        assertThat(ApiNames.camel("fee-plans")).isEqualTo("feePlans");
        assertThat(ApiNames.camel("students-by-grade")).isEqualTo("studentsByGrade");
    }
}
