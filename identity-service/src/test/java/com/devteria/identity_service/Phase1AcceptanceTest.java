package com.devteria.identity_service;

import com.devteria.identity_service.entity.AuditLog;
import com.devteria.identity_service.entity.User;
import com.devteria.identity_service.enums.Role;
import com.devteria.identity_service.enums.UserStatus;
import com.devteria.identity_service.repository.AuditLogRepository;
import com.devteria.identity_service.repository.InvalidatedTokenRepository;
import com.devteria.identity_service.repository.UserRepository;
import com.devteria.identity_service.service.UserService;
import com.devteria.identity_service.util.MutableClock;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Acceptance criteria of docs/spec/phase-1-nen-tang.md, end to end: the real security filter chain,
 * services and an in-memory H2 database. The clock is a MutableClock so the 15-minute lock can be tested.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(Phase1AcceptanceTest.ClockConfig.class)
@DisplayName("Phase 1 acceptance criteria")
class Phase1AcceptanceTest {

    static final Instant START = Instant.parse("2026-12-12T02:00:00Z"); // 09:00 in Vietnam
    static final String ADMIN = "admin.test";
    static final String ADMIN_PASSWORD = "AdminPass123";
    static final String TEACHER = "teacher@example.com";
    static final String FAMILY = "0912345678";
    static final String PASSWORD = "Password123";

    @TestConfiguration
    static class ClockConfig {
        @Bean
        @Primary
        MutableClock testClock() {
            return new MutableClock(START, ZoneId.of("Asia/Ho_Chi_Minh"));
        }
    }

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired MutableClock clock;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired UserRepository userRepository;
    @Autowired AuditLogRepository auditLogRepository;
    @Autowired InvalidatedTokenRepository invalidatedTokenRepository;
    @Autowired UserService userService;

    User admin;
    String adminToken;

    @BeforeEach
    void setUp() throws Exception {
        clock.setInstant(START);
        auditLogRepository.deleteAll();
        invalidatedTokenRepository.deleteAll();
        userRepository.deleteAll();
        admin = saveUser(ADMIN, Role.ADMIN, ADMIN_PASSWORD, false);
        adminToken = loginToken(ADMIN, ADMIN_PASSWORD);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    // ---------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("1. Admin creates an account of each role; the new user must change the password first")
    class CreateAccounts {

        @ParameterizedTest(name = "{0}")
        @EnumSource(Role.class)
        void adminCreatesAccountAndNewUserMustChangePassword(Role role) throws Exception {
            String username = switch (role) {
                case ADMIN -> "giaovu";
                case TEACHER -> "new.teacher@example.com";
                case FAMILY -> "0987654321";
            };

            JsonNode created = result(send(post("/admin/users"), adminToken,
                    Map.of("username", username, "role", role.name(), "fullName", "Nguyễn Văn A"))
                    .andExpect(status().isOk()));
            assertThat(created.at("/user/role").asText()).isEqualTo(role.name());
            assertThat(created.at("/user/status").asText()).isEqualTo("ACTIVE");
            assertThat(created.at("/user/mustChangePassword").asBoolean()).isTrue();
            String temporaryPassword = created.at("/temporaryPassword").asText();
            assertThat(temporaryPassword).hasSizeGreaterThanOrEqualTo(8);

            // The first login works, and tells the frontend the role and that the password must change.
            JsonNode login = result(login(username, temporaryPassword).andExpect(status().isOk()));
            assertThat(login.at("/role").asText()).isEqualTo(role.name());
            assertThat(login.at("/mustChangePassword").asBoolean()).isTrue();
            String token = login.at("/token").asText();

            // The server refuses other APIs until the password is changed.
            send(put("/me"), token, Map.of("fullName", "X"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value(1012));
            if (role == Role.ADMIN) {
                send(get("/admin/users"), token, null)
                        .andExpect(status().isForbidden())
                        .andExpect(jsonPath("$.code").value(1012));
            }
            // ...except reading the own profile and changing the password.
            send(get("/me"), token, null).andExpect(status().isOk());

            send(post("/me/change-password"), token,
                    Map.of("currentPassword", temporaryPassword, "newPassword", "MyNewPass1"))
                    .andExpect(status().isOk());

            send(put("/me"), token, Map.of("fullName", "Nguyễn Văn B")).andExpect(status().isOk());
            JsonNode secondLogin = result(login(username, "MyNewPass1").andExpect(status().isOk()));
            assertThat(secondLogin.at("/mustChangePassword").asBoolean()).isFalse();
            login(username, temporaryPassword).andExpect(jsonPath("$.code").value(1005));
        }

        @Test
        @DisplayName("TEACHER and FAMILY usernames must be a phone number or an email (BR-01)")
        void usernameFormatIsCheckedForTeacherAndFamily() throws Exception {
            for (Role role : List.of(Role.TEACHER, Role.FAMILY)) {
                send(post("/admin/users"), adminToken, Map.of("username", "not-a-phone", "role", role.name()))
                        .andExpect(status().isBadRequest())
                        .andExpect(jsonPath("$.code").value(1015));
            }
            send(post("/admin/users"), adminToken, Map.of("username", "Parent@Example.com", "role", "FAMILY"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.result.user.username").value("parent@example.com"));
            send(post("/admin/users"), adminToken, Map.of("username", "0911222333", "role", "TEACHER"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.result.user.phone").value("0911222333"));
        }

        @Test
        @DisplayName("Usernames are unique (BR-01)")
        void usernameIsUnique() throws Exception {
            saveUser(FAMILY, Role.FAMILY, PASSWORD, false);
            send(post("/admin/users"), adminToken, Map.of("username", "0912 345 678", "role", "FAMILY"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value(1001));
        }

        @Test
        @DisplayName("A new password needs at least 8 characters and must differ from the old one")
        void passwordRules() throws Exception {
            saveUser(TEACHER, Role.TEACHER, PASSWORD, true);
            String token = loginToken(TEACHER, PASSWORD);
            send(post("/me/change-password"), token, Map.of("currentPassword", PASSWORD, "newPassword", "short7!"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value(1003))
                    .andExpect(jsonPath("$.message").value("Password must be at least 8 characters"));
            send(post("/me/change-password"), token, Map.of("currentPassword", PASSWORD, "newPassword", PASSWORD))
                    .andExpect(jsonPath("$.code").value(1014));
            send(post("/me/change-password"), token, Map.of("currentPassword", "wrong-one", "newPassword", "Another123"))
                    .andExpect(jsonPath("$.code").value(1013));
            User teacher = userRepository.findByUsername(TEACHER).orElseThrow();
            assertThat(passwordEncoder.matches(PASSWORD, teacher.getPasswordHash())).isTrue();
            assertThat(teacher.isMustChangePassword()).isTrue();
        }

        @Test
        @DisplayName("Passwords are stored as bcrypt hashes")
        void passwordsAreBcrypt() throws Exception {
            String temporary = result(send(post("/admin/users"), adminToken, Map.of("username", TEACHER, "role", "TEACHER")))
                    .at("/temporaryPassword").asText();
            String hash = userRepository.findByUsername(TEACHER).orElseThrow().getPasswordHash();
            assertThat(hash).startsWith("$2a$").doesNotContain(temporary);
        }

        @Test
        @DisplayName("Admin reset password issues a temporary password that must be changed")
        void resetPassword() throws Exception {
            User teacher = saveUser(TEACHER, Role.TEACHER, PASSWORD, false);
            String temporary = result(send(post("/admin/users/" + teacher.getId() + "/reset-password"), adminToken, null)
                    .andExpect(status().isOk())).at("/temporaryPassword").asText();

            login(TEACHER, PASSWORD).andExpect(jsonPath("$.code").value(1005));
            login(TEACHER, temporary).andExpect(jsonPath("$.result.mustChangePassword").value(true));
        }

        @Test
        @DisplayName("There is no API to delete an account")
        void accountsCannotBeDeleted() throws Exception {
            User teacher = saveUser(TEACHER, Role.TEACHER, PASSWORD, false);
            send(request(HttpMethod.DELETE, "/admin/users/" + teacher.getId()), adminToken, null)
                    .andExpect(status().is4xxClientError());
            assertThat(userRepository.findById(teacher.getId())).isPresent();
        }
    }

    // ---------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("2. Five wrong passwords lock the account for 15 minutes (BR-02)")
    class TemporaryLock {

        @Test
        @DisplayName("The 5th wrong password locks the account; it opens again after 15 minutes")
        void fiveWrongPasswordsLockFor15Minutes() throws Exception {
            saveUser(TEACHER, Role.TEACHER, PASSWORD, false);

            for (int i = 1; i <= 4; i++) {
                login(TEACHER, "wrong-" + i).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value(1005));
            }
            login(TEACHER, "wrong-5").andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(1011));

            User locked = userRepository.findByUsername(TEACHER).orElseThrow();
            assertThat(locked.getLockedUntil()).isEqualTo(START.plus(Duration.ofMinutes(15)));

            // The right password doesn't help during the lock.
            login(TEACHER, PASSWORD).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(1011));
            clock.advance(Duration.ofMinutes(14).plusSeconds(59));
            login(TEACHER, PASSWORD).andExpect(jsonPath("$.code").value(1011));

            // After 15 minutes the account opens again on its own.
            clock.advance(Duration.ofSeconds(2));
            login(TEACHER, PASSWORD).andExpect(status().isOk()).andExpect(jsonPath("$.result.token").isNotEmpty());
            assertThat(userRepository.findByUsername(TEACHER).orElseThrow().getFailedLoginCount()).isZero();
        }

        @Test
        @DisplayName("Only failures in a row count: a successful login resets the count")
        void successfulLoginResetsCount() throws Exception {
            saveUser(FAMILY, Role.FAMILY, PASSWORD, false);
            for (int i = 0; i < 4; i++) {
                login(FAMILY, "wrong").andExpect(jsonPath("$.code").value(1005));
            }
            login(FAMILY, PASSWORD).andExpect(status().isOk());
            for (int i = 0; i < 4; i++) {
                login(FAMILY, "wrong").andExpect(jsonPath("$.code").value(1005));
            }
            login(FAMILY, PASSWORD).andExpect(status().isOk());
        }

        @Test
        @DisplayName("An unknown username gets the same answer as a wrong password")
        void unknownUsername() throws Exception {
            login("nobody@example.com", PASSWORD).andExpect(jsonPath("$.code").value(1005));
        }

        @Test
        @DisplayName("Admin unlock lifts the temporary lock")
        void adminUnlockLiftsTemporaryLock() throws Exception {
            User teacher = saveUser(TEACHER, Role.TEACHER, PASSWORD, false);
            for (int i = 0; i < 5; i++) {
                login(TEACHER, "wrong");
            }
            login(TEACHER, PASSWORD).andExpect(jsonPath("$.code").value(1011));

            send(post("/admin/users/" + teacher.getId() + "/unlock"), adminToken, null).andExpect(status().isOk());
            login(TEACHER, PASSWORD).andExpect(status().isOk());
        }

        @Test
        @DisplayName("An account the Admin locks can't log in, and its tokens stop working at once")
        void adminLockBlocksLoginAndExistingTokens() throws Exception {
            User teacher = saveUser(TEACHER, Role.TEACHER, PASSWORD, false);
            String token = loginToken(TEACHER, PASSWORD);

            send(post("/admin/users/" + teacher.getId() + "/lock"), adminToken, null)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.result.status").value("LOCKED"));

            send(get("/me"), token, null).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(1010));
            login(TEACHER, PASSWORD).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(1010));
            clock.advance(Duration.ofDays(1));
            login(TEACHER, PASSWORD).andExpect(jsonPath("$.code").value(1010));

            send(post("/admin/users/" + teacher.getId() + "/unlock"), adminToken, null).andExpect(status().isOk());
            login(TEACHER, PASSWORD).andExpect(status().isOk());
        }

        @Test
        @DisplayName("An Admin can't lock their own account")
        void adminCannotLockSelf() throws Exception {
            send(post("/admin/users/" + admin.getId() + "/lock"), adminToken, null)
                    .andExpect(jsonPath("$.code").value(1019));
        }

        @Test
        @DisplayName("A logged-out token is refused")
        void logout() throws Exception {
            saveUser(TEACHER, Role.TEACHER, PASSWORD, false);
            String token = loginToken(TEACHER, PASSWORD);
            send(post("/auth/logout"), null, Map.of("token", token)).andExpect(status().isOk());
            send(get("/me"), token, null).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(1007));
        }
    }

    // ---------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("3. TEACHER / FAMILY calling an Admin API get 403")
    class RoleAccess {

        static Stream<Arguments> adminEndpointsForNonAdmins() {
            List<String[]> endpoints = List.of(
                    new String[]{"GET", "/admin/users"},
                    new String[]{"POST", "/admin/users"},
                    new String[]{"GET", "/admin/users/{id}"},
                    new String[]{"PUT", "/admin/users/{id}"},
                    new String[]{"POST", "/admin/users/{id}/lock"},
                    new String[]{"POST", "/admin/users/{id}/unlock"},
                    new String[]{"POST", "/admin/users/{id}/reset-password"},
                    new String[]{"GET", "/admin/audit-logs"},
                    new String[]{"GET", "/admin/audit-logs/tables"});
            return Stream.of(Role.TEACHER, Role.FAMILY)
                    .flatMap(role -> endpoints.stream().map(e -> Arguments.of(role, e[0], e[1])));
        }

        @ParameterizedTest(name = "{0} {1} {2}")
        @MethodSource("adminEndpointsForNonAdmins")
        void nonAdminGets403(Role role, String method, String path) throws Exception {
            String username = role == Role.TEACHER ? TEACHER : FAMILY;
            saveUser(username, role, PASSWORD, false);
            String token = loginToken(username, PASSWORD);
            Object body = method.equals("GET") ? null
                    : Map.of("username", "0900000000", "role", "ADMIN", "fullName", "hacked");

            send(request(HttpMethod.valueOf(method), path.replace("{id}", admin.getId())), token, body)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value(1006));

            // Nothing changed.
            assertThat(userRepository.count()).isEqualTo(2);
            User adminAfter = userRepository.findById(admin.getId()).orElseThrow();
            assertThat(adminAfter.getStatus()).isEqualTo(UserStatus.ACTIVE);
            assertThat(adminAfter.getFullName()).isNull();
            assertThat(adminAfter.isMustChangePassword()).isFalse();
            assertThat(auditLogRepository.count()).isZero();
        }

        @Test
        @DisplayName("Admin is allowed on the same APIs")
        void adminIsAllowed() throws Exception {
            send(get("/admin/users"), adminToken, null).andExpect(status().isOk())
                    .andExpect(jsonPath("$.result.totalElements").value(1));
            send(get("/admin/audit-logs"), adminToken, null).andExpect(status().isOk());
        }

        @Test
        @DisplayName("Every role can read and edit its own profile")
        void everyRoleCanUseOwnProfile() throws Exception {
            saveUser(TEACHER, Role.TEACHER, PASSWORD, false);
            saveUser(FAMILY, Role.FAMILY, PASSWORD, false);
            for (String username : List.of(TEACHER, FAMILY, ADMIN)) {
                String token = username.equals(ADMIN) ? adminToken : loginToken(username, PASSWORD);
                send(get("/me"), token, null).andExpect(status().isOk())
                        .andExpect(jsonPath("$.result.username").value(username));
                send(put("/me"), token, Map.of("fullName", "Tên mới", "phone", "0911111111"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.result.fullName").value("Tên mới"));
            }
            send(put("/me"), adminToken, Map.of("phone", "123")).andExpect(jsonPath("$.code").value(1017));
            send(put("/me"), adminToken, Map.of("email", "not-an-email")).andExpect(jsonPath("$.code").value(1016));
        }

        @Test
        @DisplayName("No token gets 401")
        void noTokenGets401() throws Exception {
            mockMvc.perform(get("/admin/users")).andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value(1007));
            mockMvc.perform(get("/me")).andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("The site's address is not checked here (the API gateway does CORS), so any domain can go live")
        void originIsLeftToTheGateway() throws Exception {
            mockMvc.perform(get("/me").header("Origin", "https://trungtam.example")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("Sign-up is closed: only an Admin creates accounts")
        void noPublicSignUp() throws Exception {
            mockMvc.perform(post("/users").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"username\":\"x@example.com\",\"password\":\"Password123\"}"))
                    .andExpect(status().isUnauthorized());
            mockMvc.perform(post("/admin/users").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"username\":\"x@example.com\",\"role\":\"ADMIN\"}"))
                    .andExpect(status().isUnauthorized());
            assertThat(userRepository.count()).isEqualTo(1);
        }

        @Test
        @DisplayName("Service methods check the role too, not only the URL rules")
        void serviceMethodsCheckRole() {
            SecurityContextHolder.getContext().setAuthentication(
                    new TestingAuthenticationToken(TEACHER, null, "ROLE_TEACHER"));
            assertThatThrownBy(() -> userService.getUser(admin.getId()))
                    .isInstanceOf(AuthorizationDeniedException.class);
        }
    }

    // ---------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("4. Every create / update of an account writes an AuditLog row with old / new values")
    class Audit {

        @Test
        @DisplayName("Admin create, update, lock, unlock and reset each write a row")
        void createAndUpdateWriteAuditRows() throws Exception {
            JsonNode created = result(send(post("/admin/users"), adminToken,
                    Map.of("username", TEACHER, "role", "TEACHER", "fullName", "Trần Thị A"))
                    .andExpect(status().isOk()));
            String id = created.at("/user/id").asText();
            String temporaryPassword = created.at("/temporaryPassword").asText();

            List<AuditLog> rows = auditRows();
            assertThat(rows).hasSize(1);
            AuditLog create = rows.get(0);
            assertThat(create.getAction()).isEqualTo("CREATE");
            assertThat(create.getTableName()).isEqualTo("users");
            assertThat(create.getRecordId()).isEqualTo(id);
            assertThat(create.getUserId()).isEqualTo(admin.getId());
            assertThat(create.getIp()).isNotBlank();
            assertThat(create.getCreatedAt()).isEqualTo(START);
            assertThat(create.getOldValue()).isNull();
            assertThat(json(create.getNewValue()).get("username").asText()).isEqualTo(TEACHER);
            assertThat(json(create.getNewValue()).get("role").asText()).isEqualTo("TEACHER");
            assertThat(json(create.getNewValue()).get("fullName").asText()).isEqualTo("Trần Thị A");

            send(put("/admin/users/" + id), adminToken, Map.of("fullName", "Trần Thị B", "phone", "0901234567"))
                    .andExpect(status().isOk());
            AuditLog update = auditRows().get(1);
            assertThat(update.getAction()).isEqualTo("UPDATE");
            assertThat(update.getRecordId()).isEqualTo(id);
            assertThat(json(update.getOldValue()).get("fullName").asText()).isEqualTo("Trần Thị A");
            assertThat(json(update.getNewValue()).get("fullName").asText()).isEqualTo("Trần Thị B");
            assertThat(json(update.getNewValue()).get("phone").asText()).isEqualTo("0901234567");

            send(post("/admin/users/" + id + "/lock"), adminToken, null).andExpect(status().isOk());
            send(post("/admin/users/" + id + "/unlock"), adminToken, null).andExpect(status().isOk());
            send(post("/admin/users/" + id + "/reset-password"), adminToken, null).andExpect(status().isOk());

            List<AuditLog> all = auditRows();
            assertThat(all).extracting(AuditLog::getAction)
                    .containsExactly("CREATE", "UPDATE", "LOCK", "UNLOCK", "RESET_PASSWORD");
            assertThat(json(all.get(2).getOldValue()).get("status").asText()).isEqualTo("ACTIVE");
            assertThat(json(all.get(2).getNewValue()).get("status").asText()).isEqualTo("LOCKED");
            assertThat(json(all.get(3).getOldValue()).get("status").asText()).isEqualTo("LOCKED");
            assertThat(json(all.get(3).getNewValue()).get("status").asText()).isEqualTo("ACTIVE");

            // Password hashes and temporary passwords never reach the audit log.
            assertThat(all).allSatisfy(row -> {
                String text = row.getOldValue() + " " + row.getNewValue();
                assertThat(text).doesNotContain("passwordHash").doesNotContain("$2a$").doesNotContain(temporaryPassword);
            });
        }

        @Test
        @DisplayName("A user's own profile update and password change are logged with the user as actor")
        void ownChangesAreLogged() throws Exception {
            User family = saveUser(FAMILY, Role.FAMILY, PASSWORD, true);
            String token = loginToken(FAMILY, PASSWORD);
            send(post("/me/change-password"), token, Map.of("currentPassword", PASSWORD, "newPassword", "NewPass456"))
                    .andExpect(status().isOk());
            send(put("/me"), token, Map.of("fullName", "Phụ huynh", "email", "PH@Example.com")).andExpect(status().isOk());

            List<AuditLog> rows = auditRows();
            assertThat(rows).extracting(AuditLog::getAction).containsExactly("CHANGE_PASSWORD", "UPDATE");
            assertThat(rows).allSatisfy(row -> {
                assertThat(row.getUserId()).isEqualTo(family.getId());
                assertThat(row.getRecordId()).isEqualTo(family.getId());
            });
            assertThat(json(rows.get(0).getOldValue()).get("mustChangePassword").asBoolean()).isTrue();
            assertThat(json(rows.get(0).getNewValue()).get("mustChangePassword").asBoolean()).isFalse();
            assertThat(json(rows.get(1).getOldValue()).get("fullName").isNull()).isTrue();
            assertThat(json(rows.get(1).getNewValue()).get("fullName").asText()).isEqualTo("Phụ huynh");
            assertThat(json(rows.get(1).getNewValue()).get("email").asText()).isEqualTo("ph@example.com");
        }

        @Test
        @DisplayName("The temporary lock is logged as a system action")
        void autoLockIsLogged() throws Exception {
            User teacher = saveUser(TEACHER, Role.TEACHER, PASSWORD, false);
            for (int i = 0; i < 5; i++) {
                login(TEACHER, "wrong");
            }
            List<AuditLog> rows = auditRows();
            assertThat(rows).hasSize(1);
            assertThat(rows.get(0).getAction()).isEqualTo("AUTO_LOCK");
            assertThat(rows.get(0).getUserId()).isNull();
            assertThat(rows.get(0).getRecordId()).isEqualTo(teacher.getId());
        }

        @Test
        @DisplayName("Admin filters the audit log by user, date and table")
        void adminFiltersAuditLog() throws Exception {
            send(post("/admin/users"), adminToken, Map.of("username", TEACHER, "role", "TEACHER")).andExpect(status().isOk());
            clock.advance(Duration.ofDays(1));
            send(post("/admin/users"), adminToken, Map.of("username", FAMILY, "role", "FAMILY")).andExpect(status().isOk());
            User family = userRepository.findByUsername(FAMILY).orElseThrow();
            String familyToken = loginToken(FAMILY, resetPasswordAndChange(family));
            send(put("/me"), familyToken, Map.of("fullName", "PH")).andExpect(status().isOk());
            // Rows so far: day 1 CREATE teacher; day 2 CREATE family, RESET_PASSWORD (admin), CHANGE_PASSWORD, UPDATE (family).

            JsonNode all = result(send(get("/admin/audit-logs"), adminToken, null).andExpect(status().isOk()));
            assertThat(all.at("/totalElements").asInt()).isEqualTo(5);
            // Newest first, with the actor's username.
            assertThat(all.at("/items/0/action").asText()).isEqualTo("UPDATE");
            assertThat(all.at("/items/0/username").asText()).isEqualTo(FAMILY);

            JsonNode byAdmin = result(send(get("/admin/audit-logs?userId=" + admin.getId()), adminToken, null));
            assertThat(byAdmin.at("/totalElements").asInt()).isEqualTo(3);

            JsonNode firstDay = result(send(get("/admin/audit-logs?from=2026-12-12&to=2026-12-12"), adminToken, null));
            assertThat(firstDay.at("/totalElements").asInt()).isEqualTo(1);
            assertThat(firstDay.at("/items/0/recordId").asText())
                    .isEqualTo(userRepository.findByUsername(TEACHER).orElseThrow().getId());

            JsonNode secondDay = result(send(get("/admin/audit-logs?from=2026-12-13"), adminToken, null));
            assertThat(secondDay.at("/totalElements").asInt()).isEqualTo(4);

            JsonNode byTable = result(send(get("/admin/audit-logs?table=users"), adminToken, null));
            assertThat(byTable.at("/totalElements").asInt()).isEqualTo(5);
            JsonNode otherTable = result(send(get("/admin/audit-logs?table=classes"), adminToken, null));
            assertThat(otherTable.at("/totalElements").asInt()).isZero();

            JsonNode tables = result(send(get("/admin/audit-logs/tables"), adminToken, null));
            assertThat(tables.get(0).asText()).isEqualTo("users");
        }

        private String resetPasswordAndChange(User user) throws Exception {
            String temporary = result(send(post("/admin/users/" + user.getId() + "/reset-password"), adminToken, null))
                    .at("/temporaryPassword").asText();
            String token = loginToken(user.getUsername(), temporary);
            send(post("/me/change-password"), token, Map.of("currentPassword", temporary, "newPassword", PASSWORD))
                    .andExpect(status().isOk());
            return PASSWORD;
        }
    }

    // ---------------------------------------------------------------------------------------------

    private User saveUser(String username, Role role, String password, boolean mustChangePassword) {
        return userRepository.save(User.builder()
                .username(username)
                .passwordHash(passwordEncoder.encode(password))
                .role(role)
                .status(UserStatus.ACTIVE)
                .mustChangePassword(mustChangePassword)
                .build());
    }

    private ResultActions login(String username, String password) throws Exception {
        return send(post("/auth/login"), null, Map.of("username", username, "password", password));
    }

    private String loginToken(String username, String password) throws Exception {
        return result(login(username, password).andExpect(status().isOk())).at("/token").asText();
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String token, Object body) throws Exception {
        if (token != null) {
            request.header(AUTHORIZATION, "Bearer " + token);
        }
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body));
        }
        return mockMvc.perform(request);
    }

    private JsonNode result(ResultActions actions) throws Exception {
        return objectMapper.readTree(actions.andReturn().getResponse().getContentAsString()).get("result");
    }

    private JsonNode json(String value) throws Exception {
        return objectMapper.readTree(value);
    }

    private List<AuditLog> auditRows() {
        return auditLogRepository.findAll(Sort.by("id"));
    }
}
