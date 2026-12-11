package com.devteria.identity_service.security;

import com.devteria.identity_service.entity.User;
import com.devteria.identity_service.enums.Role;
import com.devteria.identity_service.exception.ErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("DefaultDataScopeService (phase 1: only ADMIN has data scope)")
class DefaultDataScopeServiceTest {

    private DataScopeService scopeFor(Role role) {
        CurrentUserProvider provider = mock(CurrentUserProvider.class);
        when(provider.getCurrentUser()).thenReturn(User.builder().id("u").role(role).build());
        return new DefaultDataScopeService(provider);
    }

    @Test
    void adminSeesEverything() {
        DataScopeService scope = scopeFor(Role.ADMIN);
        assertThatCode(() -> scope.checkClassAccess("c1")).doesNotThrowAnyException();
        assertThatCode(() -> scope.checkStudentAccess("s1")).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"TEACHER", "FAMILY"})
    void othersSeeNothingYet(Role role) {
        DataScopeService scope = scopeFor(role);
        assertThatThrownBy(() -> scope.checkClassAccess("c1")).extracting("errorCode").isEqualTo(ErrorCode.UNAUTHORIZED);
        assertThatThrownBy(() -> scope.checkStudentAccess("s1")).extracting("errorCode").isEqualTo(ErrorCode.UNAUTHORIZED);
    }
}
