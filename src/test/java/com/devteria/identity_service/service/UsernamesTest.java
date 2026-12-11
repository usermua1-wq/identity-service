package com.devteria.identity_service.service;

import com.devteria.identity_service.enums.Role;
import com.devteria.identity_service.exception.ErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Usernames (BR-01)")
class UsernamesTest {

    @ParameterizedTest
    @CsvSource({
            "' 0912 345 678 ', 0912345678",
            "0912.345.678, 0912345678",
            "+84912345678, +84912345678",
            "' GV@Example.COM ', gv@example.com",
            "admin, admin",
            "Admin, Admin"
    })
    void normalize(String raw, String expected) {
        assertThat(Usernames.normalize(raw)).isEqualTo(expected);
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"TEACHER", "FAMILY"})
    @DisplayName("TEACHER and FAMILY may use a phone number or an email")
    void teacherAndFamilyAcceptPhoneOrEmail(Role role) {
        assertThatCode(() -> Usernames.validate("0912345678", role)).doesNotThrowAnyException();
        assertThatCode(() -> Usernames.validate("gv@example.com", role)).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(strings = {"nguyenvana", "091234", "12345678901234", "gv@example"})
    @DisplayName("TEACHER and FAMILY can't use anything else")
    void teacherAndFamilyRejectOthers(String username) {
        for (Role role : new Role[]{Role.TEACHER, Role.FAMILY}) {
            assertThatThrownBy(() -> Usernames.validate(username, role))
                    .extracting("errorCode").isEqualTo(ErrorCode.USERNAME_FORMAT_INVALID);
        }
    }

    @Test
    @DisplayName("ADMIN may use any username")
    void adminAcceptsAnything() {
        assertThatCode(() -> Usernames.validate("giaovu", Role.ADMIN)).doesNotThrowAnyException();
    }
}
