package com.devteria.identity_service.service;

import com.devteria.identity_service.configuration.AppSecurityProperties;
import com.devteria.identity_service.dto.request.UserCreationRequest;
import com.devteria.identity_service.dto.response.UserCredentialDTO;
import com.devteria.identity_service.dto.response.UserDTO;
import com.devteria.identity_service.entity.User;
import com.devteria.identity_service.enums.AuditAction;
import com.devteria.identity_service.enums.Role;
import com.devteria.identity_service.enums.UserStatus;
import com.devteria.identity_service.exception.AppException;
import com.devteria.identity_service.exception.ErrorCode;
import com.devteria.identity_service.mapper.UserMapper;
import com.devteria.identity_service.repository.UserRepository;
import com.devteria.identity_service.security.CurrentUserProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("UserService (Admin account management)")
class UserServiceTest {

    @Mock UserRepository userRepository;
    @Mock UserMapper userMapper;
    @Mock AuditService auditService;
    @Mock CurrentUserProvider currentUserProvider;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
    private UserService userService;

    @BeforeEach
    void setUp() {
        PasswordPolicy passwordPolicy = new PasswordPolicy(new AppSecurityProperties(5, Duration.ofMinutes(15), 8));
        userService = new UserService(userRepository, userMapper, passwordEncoder, passwordPolicy, auditService,
                currentUserProvider);
    }

    @Test
    @DisplayName("Creating an account issues a temporary password that must be changed, and logs it")
    void createUser() {
        when(userRepository.existsByUsername("0912345678")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(call -> {
            User user = call.getArgument(0);
            user.setId("new-id");
            return user;
        });
        when(userMapper.toUserDTO(any())).thenReturn(new UserDTO());

        UserCredentialDTO result = userService.createUser(UserCreationRequest.builder()
                .username("0912 345 678").role(Role.FAMILY).fullName("  Nguyễn Văn A ").build());

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        User user = saved.getValue();
        assertThat(user.getUsername()).isEqualTo("0912345678");
        assertThat(user.getRole()).isEqualTo(Role.FAMILY);
        assertThat(user.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(user.isMustChangePassword()).isTrue();
        assertThat(user.getFullName()).isEqualTo("Nguyễn Văn A");
        assertThat(user.getPhone()).isEqualTo("0912345678");
        assertThat(result.getTemporaryPassword()).hasSizeGreaterThanOrEqualTo(8);
        assertThat(passwordEncoder.matches(result.getTemporaryPassword(), user.getPasswordHash())).isTrue();
        verify(auditService).record(eq(AuditAction.CREATE), eq("users"), eq("new-id"), isNull(), any(UserSnapshot.class));
    }

    @Test
    @DisplayName("A TEACHER username that is neither a phone number nor an email is refused")
    void teacherUsernameFormat() {
        assertThatThrownBy(() -> userService.createUser(
                UserCreationRequest.builder().username("nguyenvana").role(Role.TEACHER).build()))
                .extracting("errorCode").isEqualTo(ErrorCode.USERNAME_FORMAT_INVALID);
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("A username already taken is refused")
    void duplicateUsername() {
        when(userRepository.existsByUsername("gv@example.com")).thenReturn(true);

        assertThatThrownBy(() -> userService.createUser(
                UserCreationRequest.builder().username("GV@example.com").role(Role.TEACHER).build()))
                .isInstanceOf(AppException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.USER_EXISTED);
    }

    @Test
    @DisplayName("Reset password sets a new temporary password, clears the temporary lock and logs it")
    void resetPassword() {
        User user = User.builder().id("u1").username("gv@example.com").passwordHash("old").role(Role.TEACHER)
                .failedLoginCount(3).lockedUntil(Instant.now().plusSeconds(600)).build();
        when(userRepository.findById("u1")).thenReturn(Optional.of(user));

        UserCredentialDTO result = userService.resetPassword("u1");

        assertThat(passwordEncoder.matches(result.getTemporaryPassword(), user.getPasswordHash())).isTrue();
        assertThat(user.isMustChangePassword()).isTrue();
        assertThat(user.getLockedUntil()).isNull();
        assertThat(user.getFailedLoginCount()).isZero();
        verify(auditService).record(eq(AuditAction.RESET_PASSWORD), eq("users"), eq("u1"),
                any(UserSnapshot.class), any(UserSnapshot.class));
    }

    @Test
    @DisplayName("An Admin can't lock their own account")
    void cannotLockSelf() {
        User me = User.builder().id("me").username("admin").role(Role.ADMIN).build();
        when(userRepository.findById("me")).thenReturn(Optional.of(me));
        when(currentUserProvider.getCurrentUser()).thenReturn(me);

        assertThatThrownBy(() -> userService.lockUser("me"))
                .extracting("errorCode").isEqualTo(ErrorCode.CANNOT_LOCK_SELF);
        assertThat(me.getStatus()).isEqualTo(UserStatus.ACTIVE);
    }

    @Test
    @DisplayName("Unknown id gives USER_NOT_FOUND")
    void unknownUser() {
        when(userRepository.findById(anyString())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getUser("missing"))
                .extracting("errorCode").isEqualTo(ErrorCode.USER_NOT_FOUND);
    }
}
