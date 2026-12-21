package com.devteria.identity_service.configuration;

import com.devteria.identity_service.controller.AuthenticationController;
import com.devteria.identity_service.controller.ProfileController;
import com.devteria.identity_service.entity.User;
import com.devteria.identity_service.enums.Role;
import com.devteria.identity_service.enums.UserStatus;
import com.devteria.identity_service.repository.InvalidatedTokenRepository;
import com.devteria.identity_service.repository.UserRepository;
import com.devteria.identity_service.service.AuditService;
import com.devteria.identity_service.service.AuthenticationService;
import com.devteria.identity_service.service.ProfileService;
import com.devteria.identity_service.util.TestTokens;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.Optional;

import static java.time.temporal.ChronoUnit.DAYS;
import static java.time.temporal.ChronoUnit.HOURS;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Sends tokens through the real security filter chain: SecurityConfig, CustomJwtDecoder,
 * AuthenticationService, AccountStatusFilter and JwtAuthenticationEntryPoint. Repositories and
 * services behind the controllers are mocked, so no database is needed.
 */
@WebMvcTest(
        controllers = {ProfileController.class, AuthenticationController.class},
        properties = {
                "spring.jwt.signingKey=" + TokenSecurityTest.SIGNING_KEY,
                "spring.jwt.token-duration=3600",
                "spring.jwt.refreshable-duration=7200"
        })
@Import({SecurityConfig.class, CustomJwtDecoder.class, AuthenticationService.class, AppConfig.class})
@EnableConfigurationProperties(AppSecurityProperties.class)
@DisplayName("Token checks through the security filter chain")
class TokenSecurityTest {

    static final String SIGNING_KEY = "test-signing-key-for-hs512-that-is-at-least-sixty-four-bytes-long-0123";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AuthenticationService authenticationService;

    @MockBean
    private ProfileService profileService;

    @MockBean
    private AuditService auditService;

    @MockBean
    private UserRepository userRepository;

    @MockBean
    private InvalidatedTokenRepository invalidatedTokenRepository;

    private static User user(String username, Role role) {
        return User.builder().username(username).role(role).status(UserStatus.ACTIVE).build();
    }

    @Test
    @DisplayName("A valid token reaches a protected endpoint")
    void validTokenIsAccepted() throws Exception {
        User user = user("testuser", Role.TEACHER);
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(user));
        String token = authenticationService.generateToken(user);

        mockMvc.perform(get("/me").header(AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("A valid token for an account that no longer exists gets 401")
    void tokenOfMissingAccountIsRejected() throws Exception {
        expectUnauthenticated(authenticationService.generateToken(user("ghost", Role.TEACHER)));
    }

    @Test
    @DisplayName("An expired token gets 401")
    void expiredTokenIsRejected() throws Exception {
        Instant twoHoursAgo = Instant.now().minus(2, HOURS);

        expectUnauthenticated(TestTokens.sign(SIGNING_KEY, "testuser", twoHoursAgo, twoHoursAgo.plus(1, HOURS)));
    }

    @Test
    @DisplayName("A token signed with another key gets 401")
    void forgedTokenIsRejected() throws Exception {
        Instant now = Instant.now();

        expectUnauthenticated(TestTokens.sign(TestTokens.OTHER_KEY, "testuser", now, now.plus(1, HOURS)));
    }

    @Test
    @DisplayName("A logged-out token gets 401")
    void loggedOutTokenIsRejected() throws Exception {
        when(invalidatedTokenRepository.existsById(anyString())).thenReturn(true);

        expectUnauthenticated(authenticationService.generateToken(user("testuser", Role.TEACHER)));
    }

    @Test
    @DisplayName("A malformed token gets 401")
    void malformedTokenIsRejected() throws Exception {
        expectUnauthenticated("not-a-jwt");
    }

    @Test
    @DisplayName("A forged admin token can't be swapped for a real one at /auth/refresh")
    void forgedTokenCannotBeRefreshed() throws Exception {
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(user("admin", Role.ADMIN)));
        Instant longAgo = Instant.now().minus(30, DAYS);
        String forged = TestTokens.sign(TestTokens.OTHER_KEY, "admin", longAgo, longAgo.plus(1, HOURS));

        mockMvc.perform(post("/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + forged + "\"}"))
                .andExpect(status().is4xxClientError())
                .andExpect(jsonPath("$.code").value(1007))
                .andExpect(jsonPath("$.result").doesNotExist());
        verify(invalidatedTokenRepository, never()).save(any());
    }

    private void expectUnauthenticated(String token) throws Exception {
        mockMvc.perform(get("/me").header(AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(1007));
    }
}
