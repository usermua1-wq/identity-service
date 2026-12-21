package com.devteria.identity_service.service;

import com.devteria.identity_service.configuration.AppSecurityProperties;
import com.devteria.identity_service.dto.request.AuthenticationRequest;
import com.devteria.identity_service.dto.request.VerifyTokenRequest;
import com.devteria.identity_service.dto.response.AuthenticationDTO;
import com.devteria.identity_service.entity.InvalidatedToken;
import com.devteria.identity_service.entity.User;
import com.devteria.identity_service.enums.AuditAction;
import com.devteria.identity_service.enums.Role;
import com.devteria.identity_service.enums.UserStatus;
import com.devteria.identity_service.exception.AppException;
import com.devteria.identity_service.exception.ErrorCode;
import com.devteria.identity_service.repository.InvalidatedTokenRepository;
import com.devteria.identity_service.repository.UserRepository;
import com.devteria.identity_service.util.MutableClock;
import com.devteria.identity_service.util.TestTokens;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Optional;

import static java.time.temporal.ChronoUnit.DAYS;
import static java.time.temporal.ChronoUnit.HOURS;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("AuthenticationService")
class AuthenticationServiceTest {

    private static final String SIGNING_KEY = "your-256-bit-secret-key-for-hs512-algorithm-minimum-32-bytes-required";
    private static final Instant NOW = Instant.parse("2026-12-12T02:00:00Z");
    private static final PasswordEncoder PASSWORD_ENCODER = new BCryptPasswordEncoder(4);
    private static final String PASSWORD = "password123";
    private static final String PASSWORD_HASH = PASSWORD_ENCODER.encode(PASSWORD);

    @Mock
    private UserRepository userRepository;
    @Mock
    private InvalidatedTokenRepository invalidatedTokenRepository;
    @Mock
    private AuditService auditService;

    private final MutableClock clock = new MutableClock(NOW, ZoneId.of("Asia/Ho_Chi_Minh"));
    private AuthenticationService authenticationService;
    private User testUser;

    @BeforeEach
    void setUp() {
        authenticationService = service(new AppSecurityProperties(5, Duration.ofMinutes(15), 8));
        testUser = User.builder()
                .id("user-123")
                .username("0912345678")
                .passwordHash(PASSWORD_HASH)
                .role(Role.TEACHER)
                .status(UserStatus.ACTIVE)
                .build();
    }

    private AuthenticationService service(AppSecurityProperties properties) {
        AuthenticationService service = new AuthenticationService(userRepository, invalidatedTokenRepository,
                PASSWORD_ENCODER, properties, auditService, clock);
        ReflectionTestUtils.setField(service, "SIGNED_KEY", SIGNING_KEY);
        ReflectionTestUtils.setField(service, "TOKEN_DURATION", 3600L);
        ReflectionTestUtils.setField(service, "REFRESHABLE_DURATION", 604800L);
        return service;
    }

    // ---- Login ----

    @Test
    @DisplayName("A correct password returns a token, the role and the must-change flag, and resets the count")
    void loginSuccess() {
        testUser.setFailedLoginCount(3);
        testUser.setMustChangePassword(true);
        when(userRepository.findByUsername("0912345678")).thenReturn(Optional.of(testUser));

        AuthenticationDTO result = authenticationService.authenticate(login(PASSWORD));

        assertThat(result.isAuthenticated()).isTrue();
        assertThat(result.getToken()).isNotBlank();
        assertThat(result.getRole()).isEqualTo(Role.TEACHER);
        assertThat(result.isMustChangePassword()).isTrue();
        assertThat(testUser.getFailedLoginCount()).isZero();
        assertThat(testUser.getLastLogin()).isEqualTo(NOW);
    }

    @Test
    @DisplayName("The username is normalized before lookup")
    void loginNormalizesUsername() {
        when(userRepository.findByUsername("0912345678")).thenReturn(Optional.of(testUser));

        AuthenticationDTO result = authenticationService.authenticate(
                AuthenticationRequest.builder().username(" 0912 345 678 ").password(PASSWORD).build());

        assertThat(result.isAuthenticated()).isTrue();
    }

    @Test
    @DisplayName("An unknown user gets WRONG_PASSWORD, not USER_NOT_FOUND")
    void unknownUser() {
        when(userRepository.findByUsername(any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authenticationService.authenticate(login(PASSWORD)))
                .extracting("errorCode").isEqualTo(ErrorCode.WRONG_PASSWORD);
    }

    @Test
    @DisplayName("A wrong password counts one failure")
    void wrongPasswordCountsFailure() {
        when(userRepository.findByUsername("0912345678")).thenReturn(Optional.of(testUser));

        assertThatThrownBy(() -> authenticationService.authenticate(login("wrong")))
                .extracting("errorCode").isEqualTo(ErrorCode.WRONG_PASSWORD);
        assertThat(testUser.getFailedLoginCount()).isEqualTo(1);
        assertThat(testUser.getLockedUntil()).isNull();
        verify(userRepository).save(testUser);
    }

    @Test
    @DisplayName("The 5th wrong password in a row locks the account for 15 minutes and logs it")
    void fifthFailureLocks() {
        testUser.setFailedLoginCount(4);
        when(userRepository.findByUsername("0912345678")).thenReturn(Optional.of(testUser));

        assertThatThrownBy(() -> authenticationService.authenticate(login("wrong")))
                .isInstanceOf(AppException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.ACCOUNT_TEMPORARILY_LOCKED);
        assertThat(testUser.getLockedUntil()).isEqualTo(NOW.plus(Duration.ofMinutes(15)));
        assertThat(testUser.getFailedLoginCount()).isZero();
        verify(auditService).record(eq(AuditAction.AUTO_LOCK), eq(AuditService.USERS_TABLE), eq("user-123"),
                any(UserSnapshot.class), any(UserSnapshot.class));
    }

    @Test
    @DisplayName("The lock message says until when, in the local time zone")
    void lockMessageShowsTime() {
        testUser.setLockedUntil(NOW.plus(Duration.ofMinutes(15)));
        when(userRepository.findByUsername("0912345678")).thenReturn(Optional.of(testUser));

        assertThatThrownBy(() -> authenticationService.authenticate(login(PASSWORD)))
                .hasMessageContaining("09:15 12/12/2026");
    }

    @Test
    @DisplayName("During the lock even the right password is refused; after it, login works")
    void lockExpires() {
        testUser.setLockedUntil(NOW.plus(Duration.ofMinutes(15)));
        when(userRepository.findByUsername("0912345678")).thenReturn(Optional.of(testUser));

        clock.advance(Duration.ofMinutes(15).minusSeconds(1));
        assertThatThrownBy(() -> authenticationService.authenticate(login(PASSWORD)))
                .extracting("errorCode").isEqualTo(ErrorCode.ACCOUNT_TEMPORARILY_LOCKED);

        clock.advance(Duration.ofSeconds(1));
        assertThat(authenticationService.authenticate(login(PASSWORD)).isAuthenticated()).isTrue();
        assertThat(testUser.getLockedUntil()).isNull();
    }

    @Test
    @DisplayName("The limit and the lock duration come from configuration, not hard-coded")
    void limitsAreConfigurable() {
        AuthenticationService strict = service(new AppSecurityProperties(3, Duration.ofMinutes(1), 8));
        when(userRepository.findByUsername("0912345678")).thenReturn(Optional.of(testUser));

        for (int i = 0; i < 2; i++) {
            assertThatThrownBy(() -> strict.authenticate(login("wrong")))
                    .extracting("errorCode").isEqualTo(ErrorCode.WRONG_PASSWORD);
        }
        assertThatThrownBy(() -> strict.authenticate(login("wrong")))
                .extracting("errorCode").isEqualTo(ErrorCode.ACCOUNT_TEMPORARILY_LOCKED);
        assertThat(testUser.getLockedUntil()).isEqualTo(NOW.plus(Duration.ofMinutes(1)));
    }

    @Test
    @DisplayName("An account the Admin locked can't log in, even with the right password")
    void adminLockedAccount() {
        testUser.setStatus(UserStatus.LOCKED);
        when(userRepository.findByUsername("0912345678")).thenReturn(Optional.of(testUser));

        assertThatThrownBy(() -> authenticationService.authenticate(login(PASSWORD)))
                .extracting("errorCode").isEqualTo(ErrorCode.ACCOUNT_LOCKED);
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("The token's scope is ROLE_<role>")
    void tokenScope() throws Exception {
        String token = authenticationService.generateToken(testUser);

        SignedJWT jwt = SignedJWT.parse(token);
        assertThat(jwt.getJWTClaimsSet().getSubject()).isEqualTo("0912345678");
        assertThat(jwt.getJWTClaimsSet().getStringClaim("scope")).isEqualTo("ROLE_TEACHER");
    }

    // ---- Token checks: forged and expired tokens ----

    @Test
    @DisplayName("verifyToken accepts a correctly signed, unexpired token")
    void testVerifyTokenAcceptsValidToken() throws Exception {
        String token = authenticationService.generateToken(testUser);

        assertThat(authenticationService.verifyToken(tokenRequest(token)).isValid()).isTrue();
    }

    @Test
    @DisplayName("verifyToken rejects an expired token, even when it is correctly signed")
    void testVerifyTokenRejectsExpiredToken() throws Exception {
        Instant twoHoursAgo = Instant.now().minus(2, HOURS);
        String token = TestTokens.sign(SIGNING_KEY, "testuser", twoHoursAgo, twoHoursAgo.plus(1, HOURS));

        assertThat(authenticationService.verifyToken(tokenRequest(token)).isValid()).isFalse();
    }

    @Test
    @DisplayName("verifyToken answers not valid for something that isn't a JWT")
    void testVerifyTokenRejectsGarbage() throws Exception {
        assertThat(authenticationService.verifyToken(tokenRequest("abc")).isValid()).isFalse();
        assertThat(authenticationService.verifyToken(tokenRequest("")).isValid()).isFalse();
    }

    @Test
    @DisplayName("verifyToken rejects a token signed with another key")
    void testVerifyTokenRejectsForgedToken() throws Exception {
        Instant now = Instant.now();
        String token = TestTokens.sign(TestTokens.OTHER_KEY, "testuser", now, now.plus(1, HOURS));

        assertThat(authenticationService.verifyToken(tokenRequest(token)).isValid()).isFalse();
    }

    @Test
    @DisplayName("refreshToken won't swap a forged token for a real one")
    void testRefreshRejectsForgedToken() {
        Instant longAgo = Instant.now().minus(30, DAYS);
        String forged = TestTokens.sign(TestTokens.OTHER_KEY, "admin", longAgo, longAgo.plus(1, HOURS));

        assertThatThrownBy(() -> authenticationService.refreshToken(tokenRequest(forged)))
                .isInstanceOf(AppException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.UNAUTHENTICATED);
        verify(invalidatedTokenRepository, never()).save(any());
        verifyNoInteractions(userRepository);
    }

    @Test
    @DisplayName("refreshToken rejects a correctly signed token after its refresh window")
    void testRefreshRejectsTokenPastRefreshWindow() {
        // REFRESHABLE_DURATION is 7 days in these tests.
        Instant longAgo = Instant.now().minus(30, DAYS);
        String token = TestTokens.sign(SIGNING_KEY, "0912345678", longAgo, longAgo.plus(1, HOURS));

        assertThatThrownBy(() -> authenticationService.refreshToken(tokenRequest(token)))
                .isInstanceOf(AppException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.UNAUTHENTICATED);
        verify(invalidatedTokenRepository, never()).save(any());
    }

    @Test
    @DisplayName("refreshToken accepts an expired token inside its refresh window, and revokes it")
    void testRefreshAcceptsExpiredTokenInsideWindow() throws Exception {
        Instant twoHoursAgo = Instant.now().minus(2, HOURS);
        String token = TestTokens.sign(SIGNING_KEY, "0912345678", twoHoursAgo, twoHoursAgo.plus(1, HOURS));
        when(userRepository.findByUsername("0912345678")).thenReturn(Optional.of(testUser));

        AuthenticationDTO result = authenticationService.refreshToken(tokenRequest(token));

        assertThat(result.isAuthenticated()).isTrue();
        assertThat(result.getRole()).isEqualTo(Role.TEACHER);
        assertThat(result.getToken()).isNotEqualTo(token);
        assertRevoked(token);
    }

    @Test
    @DisplayName("refreshToken refuses an account the Admin locked")
    void testRefreshRejectsLockedAccount() {
        testUser.setStatus(UserStatus.LOCKED);
        String token = authenticationService.generateToken(testUser);
        when(userRepository.findByUsername("0912345678")).thenReturn(Optional.of(testUser));

        assertThatThrownBy(() -> authenticationService.refreshToken(tokenRequest(token)))
                .extracting("errorCode").isEqualTo(ErrorCode.ACCOUNT_LOCKED);
        verify(invalidatedTokenRepository, never()).save(any());
    }

    @Test
    @DisplayName("logout revokes an expired token that could still be refreshed")
    void testLogoutRevokesExpiredTokenInsideRefreshWindow() throws Exception {
        Instant twoHoursAgo = Instant.now().minus(2, HOURS);
        String token = TestTokens.sign(SIGNING_KEY, "testuser", twoHoursAgo, twoHoursAgo.plus(1, HOURS));

        authenticationService.logout(tokenRequest(token));

        assertRevoked(token);
    }

    private static AuthenticationRequest login(String password) {
        return AuthenticationRequest.builder().username("0912345678").password(password).build();
    }

    private static VerifyTokenRequest tokenRequest(String token) {
        return VerifyTokenRequest.builder().token(token).build();
    }

    private void assertRevoked(String token) {
        ArgumentCaptor<InvalidatedToken> saved = ArgumentCaptor.forClass(InvalidatedToken.class);
        verify(invalidatedTokenRepository).save(saved.capture());
        assertThat(saved.getValue().getId()).isEqualTo(TestTokens.jwtId(token));
    }
}
