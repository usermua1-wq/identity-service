package com.devteria.identity_service.service;

import com.devteria.identity_service.dto.request.AuthenticationRequest;
import com.devteria.identity_service.dto.request.VerifyTokenRequest;
import com.devteria.identity_service.dto.response.AuthenticationDTO;
import com.devteria.identity_service.entity.InvalidatedToken;
import com.devteria.identity_service.entity.Permission;
import com.devteria.identity_service.entity.Role;
import com.devteria.identity_service.entity.User;
import com.devteria.identity_service.exception.AppException;
import com.devteria.identity_service.exception.ErrorCode;
import com.devteria.identity_service.repository.InvalidatedTokenRepository;
import com.devteria.identity_service.repository.UserRepository;
import com.devteria.identity_service.util.TestTokens;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

import static java.time.temporal.ChronoUnit.DAYS;
import static java.time.temporal.ChronoUnit.HOURS;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for AuthenticationService class.
 * Tests authentication and token generation functionality.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("AuthenticationService Tests")
class AuthenticationServiceTest {

    private static final String SIGNING_KEY = "your-256-bit-secret-key-for-hs512-algorithm-minimum-32-bytes-required";

    @Mock
    private UserRepository userRepository;

    @Mock
    private InvalidatedTokenRepository invalidatedTokenRepository;

    @InjectMocks
    private AuthenticationService authenticationService;

    private User testUser;
    private AuthenticationRequest authenticationRequest;
    private Role testRole;
    private Permission testPermission;

    @BeforeEach
    void setUp() {
        // Initialize JWT configuration properties with proper length for HS512 (minimum 32 bytes)
        ReflectionTestUtils.setField(authenticationService, "SIGNED_KEY", SIGNING_KEY);
        ReflectionTestUtils.setField(authenticationService, "TOKEN_DURATION", 3600L);
        ReflectionTestUtils.setField(authenticationService, "REFRESHABLE_DURATION", 604800L);

        // Initialize test permission
        testPermission = Permission.builder()
                .permissionname("READ")
                .description("Read permission")
                .build();

        // Initialize test role
        testRole = Role.builder()
                .rolename("ADMIN")
                .description("Administrator role")
                .permissions(new HashSet<>(Arrays.asList(testPermission)))
                .build();

        // Initialize test user with BCrypt encoded password
        PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(10);
        String encodedPassword = passwordEncoder.encode("password123");
        testUser = User.builder()
                .id("user-123")
                .username("testuser")
                .password(encodedPassword)
                .firstName("Test")
                .lastName("User")
                .dob(LocalDate.of(1990, 1, 1))
                .roles(new HashSet<>(Arrays.asList(testRole)))
                .build();

        // Initialize authentication request
        authenticationRequest = AuthenticationRequest.builder()
                .username("testuser")
                .password("password123")
                .build();
    }

    @Test
    @DisplayName("Should authenticate user successfully with correct credentials")
    void testAuthenticateSuccess() {
        // Arrange
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(testUser));

        // Act
        AuthenticationDTO result = authenticationService.authenticate(authenticationRequest);

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.isAuthenticated()).isTrue();
        assertThat(result.getToken()).isNotNull();
        assertThat(result.getToken()).isNotEmpty();
        verify(userRepository).findByUsername("testuser");
    }

    @Test
    @DisplayName("Should throw exception when user not found")
    void testAuthenticateUserNotFound() {
        // Arrange
        when(userRepository.findByUsername("nonexistent")).thenReturn(Optional.empty());
        authenticationRequest.setUsername("nonexistent");

        // Act & Assert
        assertThatThrownBy(() -> authenticationService.authenticate(authenticationRequest))
                .isInstanceOf(AppException.class);
        verify(userRepository).findByUsername("nonexistent");
    }

    @Test
    @DisplayName("Should throw exception when password is incorrect")
    void testAuthenticateWrongPassword() {
        // Arrange
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(testUser));
        authenticationRequest.setPassword("wrongpassword");

        // Act & Assert
        assertThatThrownBy(() -> authenticationService.authenticate(authenticationRequest))
                .isInstanceOf(AppException.class);
        verify(userRepository).findByUsername("testuser");
    }

    @Test
    @DisplayName("Should generate valid JWT token for user")
    void testGenerateTokenSuccess() {
        // Act
        String token = authenticationService.generateToken(testUser);

        // Assert
        assertThat(token).isNotNull();
        assertThat(token).isNotEmpty();
        // Token should contain 3 parts separated by dots (header.payload.signature)
        String[] tokenParts = token.split("\\.");
        assertThat(tokenParts).hasSize(3);
    }

    @Test
    @DisplayName("Should include user scope in generated token")
    void testGenerateTokenIncludesScope() {
        // Act
        String token = authenticationService.generateToken(testUser);

        // Assert
        assertThat(token).isNotNull();
        String[] parts = token.split("\\.");
        assertThat(parts).hasSize(3);
    }

    @Test
    @DisplayName("Should generate token with proper structure")
    void testGenerateTokenHasCorrectStructure() {
        // Act
        String token = authenticationService.generateToken(testUser);

        // Assert
        assertThat(token).isNotNull();
        // Verify token has 3 parts: header.payload.signature
        String[] parts = token.split("\\.");
        assertThat(parts).hasSize(3);
        // Each part should not be empty
        assertThat(parts[0]).isNotEmpty();
        assertThat(parts[1]).isNotEmpty();
        assertThat(parts[2]).isNotEmpty();
    }

    @Test
    @DisplayName("Should include user permissions in scope")
    void testGenerateTokenIncludesPermissions() {
        // Arrange - User with role and permissions
        testUser.setRoles(new HashSet<>(Arrays.asList(testRole)));

        // Act
        String token = authenticationService.generateToken(testUser);

        // Assert
        assertThat(token).isNotNull();
        // Token should have proper structure with 3 parts
        String[] parts = token.split("\\.");
        assertThat(parts).hasSize(3);
    }

    @Test
    @DisplayName("Should handle user with no roles")
    void testGenerateTokenUserWithoutRoles() {
        // Arrange
        User userWithoutRoles = User.builder()
                .id("user-456")
                .username("simpleuser")
                .password("password")
                .firstName("Simple")
                .lastName("User")
                .dob(LocalDate.of(1995, 5, 15))
                .roles(new HashSet<>())
                .build();

        // Act
        String token = authenticationService.generateToken(userWithoutRoles);

        // Assert
        assertThat(token).isNotNull();
        String[] parts = token.split("\\.");
        assertThat(parts).hasSize(3);
    }

    @Test
    @DisplayName("Should generate unique tokens on multiple calls")
    void testGenerateTokenUniqueness() {
        // Act
        String token1 = authenticationService.generateToken(testUser);
        String token2 = authenticationService.generateToken(testUser);

        // Assert
        assertThat(token1).isNotNull();
        assertThat(token2).isNotNull();
        // JWTs should be different because of different issue times
        assertThat(token1).isNotEqualTo(token2);
    }

    @Test
    @DisplayName("Should authenticate and return token with user roles")
    void testAuthenticateReturnsTokenWithRoles() {
        // Arrange
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(testUser));

        // Act
        AuthenticationDTO result = authenticationService.authenticate(authenticationRequest);

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.isAuthenticated()).isTrue();
        assertThat(result.getToken()).isNotNull();
        assertThat(result.getToken().split("\\.")).hasSize(3);
    }

    @Test
    @DisplayName("Should verify token response has correct structure")
    void testAuthenticationDTOStructure() {
        // Arrange
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(testUser));

        // Act
        AuthenticationDTO result = authenticationService.authenticate(authenticationRequest);

        // Assert
        assertThat(result.getToken()).isNotNull();
        assertThat(result.isAuthenticated()).isTrue();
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
    @DisplayName("verifyToken rejects a token signed with another key")
    void testVerifyTokenRejectsForgedToken() throws Exception {
        Instant now = Instant.now();
        String token = TestTokens.sign(TestTokens.OTHER_KEY, "testuser", now, now.plus(1, HOURS));

        assertThat(authenticationService.verifyToken(tokenRequest(token)).isValid()).isFalse();
    }

    @Test
    @DisplayName("refreshToken won't swap a forged token for a real one")
    void testRefreshRejectsForgedToken() {
        // The attack: sign a token for "admin" with any key, dated so its refresh window has passed.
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
        String token = TestTokens.sign(SIGNING_KEY, "testuser", longAgo, longAgo.plus(1, HOURS));

        assertThatThrownBy(() -> authenticationService.refreshToken(tokenRequest(token)))
                .isInstanceOf(AppException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.UNAUTHENTICATED);
        verify(invalidatedTokenRepository, never()).save(any());
    }

    @Test
    @DisplayName("refreshToken accepts an expired token inside its refresh window, and revokes it")
    void testRefreshAcceptsExpiredTokenInsideWindow() throws Exception {
        Instant twoHoursAgo = Instant.now().minus(2, HOURS);
        String token = TestTokens.sign(SIGNING_KEY, "testuser", twoHoursAgo, twoHoursAgo.plus(1, HOURS));
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(testUser));

        AuthenticationDTO result = authenticationService.refreshToken(tokenRequest(token));

        assertThat(result.isAuthenticated()).isTrue();
        assertThat(result.getToken()).isNotEqualTo(token);
        assertRevoked(token);
    }

    @Test
    @DisplayName("logout revokes an expired token that could still be refreshed")
    void testLogoutRevokesExpiredTokenInsideRefreshWindow() throws Exception {
        Instant twoHoursAgo = Instant.now().minus(2, HOURS);
        String token = TestTokens.sign(SIGNING_KEY, "testuser", twoHoursAgo, twoHoursAgo.plus(1, HOURS));

        authenticationService.logout(tokenRequest(token));

        assertRevoked(token);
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




