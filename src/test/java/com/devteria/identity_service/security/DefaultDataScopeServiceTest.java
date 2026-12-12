package com.devteria.identity_service.security;

import com.devteria.identity_service.entity.User;
import com.devteria.identity_service.enums.Role;
import com.devteria.identity_service.exception.ErrorCode;
import com.devteria.identity_service.repository.AccountStudentRepository;
import com.devteria.identity_service.repository.ClassRepository;
import com.devteria.identity_service.repository.EnrollmentRepository;
import com.devteria.identity_service.service.ScheduleRules;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@DisplayName("DefaultDataScopeService: Admin sees all, teachers their classes, families their students")
class DefaultDataScopeServiceTest {
    CurrentUserProvider provider = mock(CurrentUserProvider.class);
    ClassRepository classRepository = mock(ClassRepository.class);
    EnrollmentRepository enrollmentRepository = mock(EnrollmentRepository.class);
    AccountStudentRepository accountStudentRepository = mock(AccountStudentRepository.class);
    DataScopeService scope;

    @BeforeEach
    void setUp() {
        scope = new DefaultDataScopeService(provider, classRepository, enrollmentRepository, accountStudentRepository);
    }

    private void loggedInAs(Role role) {
        when(provider.getCurrentUser()).thenReturn(User.builder().id("u").role(role).build());
    }

    @Test
    void adminSeesEverythingWithoutLookups() {
        loggedInAs(Role.ADMIN);
        assertThatCode(() -> scope.checkClassAccess("c1")).doesNotThrowAnyException();
        assertThatCode(() -> scope.checkStudentAccess("s1")).doesNotThrowAnyException();
        verifyNoInteractions(classRepository, enrollmentRepository, accountStudentRepository);
    }

    @Test
    void teacherSeesOwnClassesAndTheirStudents() {
        loggedInAs(Role.TEACHER);
        when(classRepository.existsByIdAndTeacherUserId("mine", "u")).thenReturn(true);
        when(enrollmentRepository.existsByStudentIdAndClazzTeacherUserIdAndStatusIn("s1", "u", ScheduleRules.CURRENT))
                .thenReturn(true);

        assertThatCode(() -> scope.checkClassAccess("mine")).doesNotThrowAnyException();
        assertThatCode(() -> scope.checkStudentAccess("s1")).doesNotThrowAnyException();
        assertThatThrownBy(() -> scope.checkClassAccess("other")).extracting("errorCode").isEqualTo(ErrorCode.UNAUTHORIZED);
        assertThatThrownBy(() -> scope.checkStudentAccess("s2")).extracting("errorCode").isEqualTo(ErrorCode.UNAUTHORIZED);
    }

    @Test
    void familySeesLinkedStudentsAndTheirClasses() {
        loggedInAs(Role.FAMILY);
        when(accountStudentRepository.existsByUserIdAndStudentId("u", "child")).thenReturn(true);
        when(enrollmentRepository.existsForFamily("childClass", "u")).thenReturn(true);

        assertThatCode(() -> scope.checkStudentAccess("child")).doesNotThrowAnyException();
        assertThatCode(() -> scope.checkClassAccess("childClass")).doesNotThrowAnyException();
        assertThatThrownBy(() -> scope.checkStudentAccess("stranger")).extracting("errorCode").isEqualTo(ErrorCode.UNAUTHORIZED);
        assertThatThrownBy(() -> scope.checkClassAccess("otherClass")).extracting("errorCode").isEqualTo(ErrorCode.UNAUTHORIZED);
        verify(classRepository, never()).existsByIdAndTeacherUserId(anyString(), anyString());
        verify(enrollmentRepository, never()).existsByStudentIdAndClazzTeacherUserIdAndStatusIn(anyString(), anyString(), any());
    }
}
