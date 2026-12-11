package com.devteria.identity_service.configuration;

import com.devteria.identity_service.controller.AuthenticationController;
import com.devteria.identity_service.controller.PermissionController;
import com.devteria.identity_service.entity.Role;
import com.devteria.identity_service.entity.User;
import com.devteria.identity_service.repository.InvalidatedTokenRepository;
import com.devteria.identity_service.repository.UserRepository;
import com.devteria.identity_service.service.AuthenticationService;
import com.devteria.identity_service.service.PermissionService;
import com.devteria.identity_service.util.TestTokens;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;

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
 * AuthenticationService and JwtAuthenticationEntryPoint. Repositories and PermissionService
 * are mocked, so no database is needed.
 */
@WebMvcTest(
        controllers = {PermissionController.class, AuthenticationController.class},
        properties = {
                "spring.jwt.signingKey=" + TokenSecurityTest.SIGNING_KEY,
                "spring.jwt.token-duration=3600",
                "spring.jwt.refreshable-duration=7200"
        })
@Import({SecurityConfig.class, CustomJwtDecoder.class, AuthenticationService.class})
@DisplayName("Token checks through the security filter chain")
class TokenSecurityTest {

    static final String SIGNING_KEY = "test-signing-key-for-hs512-that-is-at-least-sixty-four-bytes-long-0123";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AuthenticationService authenticationService;

    @MockBean
    private PermissionService permissionService;

    @MockBean
    private UserRepository userRepository;

    @MockBean
    private InvalidatedTokenRepository invalidatedTokenRepository;

    @Test
    @DisplayName("A valid token reaches a protected endpoint")
    void validTokenIsAccepted() throws Exception {
        String token = authenticationService.generateToken(User.builder().username("testuser").build());

        mockMvc.perform(get("/permissions").header(AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());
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

        expectUnauthenticated(authenticationService.generateToken(User.builder().username("testuser").build()));
    }

    @Test
    @DisplayName("A malformed token gets 401")
    void malformedTokenIsRejected() throws Exception {
        expectUnauthenticated("not-a-jwt");
    }

    @Test
    @DisplayName("A forged admin token can't be swapped for a real one at /auth/refresh")
    void forgedTokenCannotBeRefreshed() throws Exception {
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(User.builder()
                .username("admin")
                .roles(Set.of(Role.builder().rolename("ADMIN").build()))
                .build()));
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
        mockMvc.perform(get("/permissions").header(AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(1007));
    }
}
