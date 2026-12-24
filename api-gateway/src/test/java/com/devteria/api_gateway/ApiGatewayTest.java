package com.devteria.api_gateway;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.ServerSocket;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

/** End to end through the real gateway (random port) to a fake identity service. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ApiGatewayTest {
    private static final StubService STUB;
    private static final int CLOSED_PORT;
    private static final MutableClock CLOCK = new MutableClock(Instant.parse("2026-12-21T08:00:00Z"), ZoneId.of("UTC"));

    static {
        try {
            STUB = new StubService();
            try (ServerSocket socket = new ServerSocket(0)) {
                CLOSED_PORT = socket.getLocalPort();
            }
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    @TestConfiguration
    static class ClockConfig {
        @Bean
        @Primary
        MutableClock testClock() {
            return CLOCK;
        }
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("server.port", () -> 0);
        registry.add("IDENTITY_SERVICE_URL", STUB::url);
        registry.add("spring.cloud.gateway.httpclient.response-timeout", () -> "1s");
        // Lists replace the main file's lists as a whole, so every route and both rules are given here.
        registry.add("spring.cloud.gateway.routes[0].id", () -> "identity-service");
        registry.add("spring.cloud.gateway.routes[0].uri", STUB::url);
        registry.add("spring.cloud.gateway.routes[0].predicates[0]", () -> "Path=/api/v1/identity/**");
        registry.add("spring.cloud.gateway.routes[0].filters[0]", () -> "StripPrefix=2");
        registry.add("spring.cloud.gateway.routes[1].id", () -> "down-service");
        registry.add("spring.cloud.gateway.routes[1].uri", () -> "http://127.0.0.1:" + CLOSED_PORT);
        registry.add("spring.cloud.gateway.routes[1].predicates[0]", () -> "Path=/api/v1/down/**");
        registry.add("spring.cloud.gateway.routes[1].filters[0]", () -> "StripPrefix=2");
        registry.add("spring.cloud.gateway.routes[2].id", () -> "log-service");
        registry.add("spring.cloud.gateway.routes[2].uri", STUB::url);
        registry.add("spring.cloud.gateway.routes[2].predicates[0]", () -> "Path=/api/v1/log/**");
        registry.add("spring.cloud.gateway.routes[2].filters[0]", () -> "StripPrefix=2");
        registry.add("spring.cloud.gateway.routes[3].id", () -> "report-service");
        registry.add("spring.cloud.gateway.routes[3].uri", STUB::url);
        registry.add("spring.cloud.gateway.routes[3].predicates[0]", () -> "Path=/api/v1/report/**");
        registry.add("spring.cloud.gateway.routes[3].filters[0]", () -> "StripPrefix=2");
        registry.add("spring.cloud.gateway.routes[4].id", () -> "finance-service");
        registry.add("spring.cloud.gateway.routes[4].uri", STUB::url);
        registry.add("spring.cloud.gateway.routes[4].predicates[0]", () -> "Path=/api/v1/finance/**");
        registry.add("spring.cloud.gateway.routes[4].filters[0]", () -> "StripPrefix=2");
        registry.add("app.gateway.rate-limit.rules[0].name", () -> "login");
        registry.add("app.gateway.rate-limit.rules[0].paths[0]", () -> "/api/v1/identity/auth/login");
        registry.add("app.gateway.rate-limit.rules[0].capacity", () -> 3);
        registry.add("app.gateway.rate-limit.rules[0].period", () -> "1m");
        registry.add("app.gateway.rate-limit.rules[1].name", () -> "default");
        registry.add("app.gateway.rate-limit.rules[1].paths[0]", () -> "/api/v1/**");
        registry.add("app.gateway.rate-limit.rules[1].capacity", () -> 1000);
        registry.add("app.gateway.rate-limit.rules[1].period", () -> "1m");
    }

    @Autowired
    WebTestClient client;

    @BeforeEach
    void reset() {
        STUB.reset();
        CLOCK.advance(Duration.ofHours(1)); // every rate-limit bucket is full again
    }

    @AfterAll
    static void stopStub() {
        STUB.stop();
    }

    private WebTestClient.RequestHeadersSpec<?> getMe(String token) {
        var spec = client.get().uri("/api/v1/identity/me");
        return token == null ? spec : spec.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    @Nested
    class Routing {
        @Test
        void publicLoginNeedsNoTokenAndLosesTheApiPrefix() {
            client.post().uri("/api/v1/identity/auth/login").contentType(MediaType.APPLICATION_JSON)
                    .bodyValue("{\"username\":\"admin\",\"password\":\"x\"}")
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody().jsonPath("$.result.path").isEqualTo("/identity/auth/login");
            assertThat(STUB.receivedAt("/identity/auth/login")).singleElement()
                    .satisfies(r -> assertThat(r.body()).contains("admin"));
            assertThat(STUB.receivedAt("/identity/auth/verify")).isEmpty();
        }

        @Test
        void queryStringIsKept() {
            client.get().uri("/api/v1/identity/admin/students?page=2&size=5")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + StubService.GOOD_TOKEN)
                    .exchange()
                    .expectStatus().isOk();
            assertThat(STUB.receivedAt("/identity/admin/students")).hasSize(1);
        }

        @Test
        void unknownPathAnswers404InApiResponseShape() {
            client.get().uri("/nothing-here").exchange()
                    .expectStatus().isNotFound()
                    .expectBody().jsonPath("$.code").isEqualTo(2004);
        }

        @Test
        void healthIsOpen() {
            client.get().uri("/actuator/health").exchange()
                    .expectStatus().isOk()
                    .expectBody().jsonPath("$.status").isEqualTo("UP");
        }
    }

    @Nested
    class ReportService {
        @Test
        void isRoutedButItsInternalPathsAreNot() {
            client.get().uri("/api/v1/report/classes")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + StubService.GOOD_TOKEN)
                    .exchange().expectStatus().isOk();
            assertThat(STUB.receivedAt("/report/classes")).hasSize(1);
            // What report-service reads from the identity service is closed to clients.
            client.get().uri("/api/v1/identity/internal/reports/classes")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + StubService.GOOD_TOKEN)
                    .exchange().expectStatus().isNotFound();
        }
    }

    @Nested
    class FinanceService {
        @Test
        void isRoutedButItsInternalPathsAreNot() {
            client.get().uri("/api/v1/finance/admin/invoices")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + StubService.GOOD_TOKEN)
                    .exchange().expectStatus().isOk();
            assertThat(STUB.receivedAt("/finance/admin/invoices")).hasSize(1);
            client.get().uri("/api/v1/finance/internal/students-owing")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + StubService.GOOD_TOKEN)
                    .exchange().expectStatus().isNotFound();
            client.get().uri("/api/v1/finance/admin/invoices").exchange().expectStatus().isUnauthorized();
        }
    }

    @Nested
    class LogService {
        @Test
        void searchIsRoutedWithTheToken() {
            client.get().uri("/api/v1/log/queries?api=admin.classes")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + StubService.GOOD_TOKEN)
                    .exchange()
                    .expectStatus().isOk();
            assertThat(STUB.receivedAt("/log/queries")).singleElement()
                    .satisfies(r -> assertThat(r.headers().getFirst(HttpHeaders.AUTHORIZATION)).contains(StubService.GOOD_TOKEN));
        }

        @Test
        void onlyTheLogScreensTokenCheckIsKeptOutOfTheQueryLog() {
            for (String uri : new String[] {"/api/v1/log/queries", "/api/v1/identity/me"}) {
                client.get().uri(uri).header(HttpHeaders.AUTHORIZATION, "Bearer " + StubService.GOOD_TOKEN)
                        .header("X-Query-Log", "off") // a client can't switch it off itself
                        .exchange().expectStatus().isOk();
            }
            assertThat(STUB.receivedAt("/identity/auth/verify"))
                    .extracting(r -> r.headers().getFirst("X-Query-Log")).containsExactly("off", null);
            assertThat(STUB.receivedAt("/identity/me")).singleElement()
                    .satisfies(r -> assertThat(r.headers().getFirst("X-Query-Log")).isNull());
        }

        @Test
        void internalEndpointsAreNotReachableFromOutside() {
            client.post().uri("/api/v1/log/internal/queries").header("X-Ingest-Key", "dev-log-ingest-key")
                    .contentType(MediaType.APPLICATION_JSON).bodyValue("[]")
                    .exchange()
                    .expectStatus().isNotFound()
                    .expectBody().jsonPath("$.code").isEqualTo(2004);
            client.get().uri("/api/v1/identity/internal/anything")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + StubService.GOOD_TOKEN)
                    .exchange()
                    .expectStatus().isNotFound();
            assertThat(STUB.received()).isEmpty();
        }
    }

    @Nested
    class Authentication {
        @Test
        void missingTokenIsStoppedAtTheGateway() {
            getMe(null).exchange()
                    .expectStatus().isUnauthorized()
                    .expectBody().jsonPath("$.code").isEqualTo(1007);
            assertThat(STUB.received()).isEmpty();
        }

        @Test
        void tokenTheIdentityServiceRejectsIsStopped() {
            getMe("bad-token").exchange()
                    .expectStatus().isUnauthorized()
                    .expectBody().jsonPath("$.code").isEqualTo(1007);
            assertThat(STUB.receivedAt("/identity/auth/verify")).hasSize(1);
            assertThat(STUB.receivedAt("/identity/me")).isEmpty();
        }

        @Test
        void validTokenIsForwardedUnchanged() {
            getMe(StubService.GOOD_TOKEN).exchange().expectStatus().isOk();
            assertThat(STUB.receivedAt("/identity/me")).singleElement()
                    .satisfies(r -> assertThat(r.headers().getFirst(HttpHeaders.AUTHORIZATION))
                            .isEqualTo("Bearer " + StubService.GOOD_TOKEN));
        }

        @Test
        void refreshAndLogoutPassEvenWithAnExpiredToken() {
            client.post().uri("/api/v1/identity/auth/refresh")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer expired-token")
                    .contentType(MediaType.APPLICATION_JSON).bodyValue("{\"token\":\"expired-token\"}")
                    .exchange().expectStatus().isOk();
            client.post().uri("/api/v1/identity/auth/logout")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer expired-token")
                    .contentType(MediaType.APPLICATION_JSON).bodyValue("{\"token\":\"expired-token\"}")
                    .exchange().expectStatus().isOk();
            assertThat(STUB.receivedAt("/identity/auth/verify")).isEmpty();
        }
    }

    @Nested
    class Headers {
        @Test
        void requestIdIsKeptWhenSaneAndSentBothWays() {
            getMe(StubService.GOOD_TOKEN).header("X-Request-Id", "abc-123").exchange()
                    .expectHeader().valueEquals("X-Request-Id", "abc-123");
            assertThat(STUB.receivedAt("/identity/me").get(0).headers().getFirst("X-Request-Id")).isEqualTo("abc-123");
        }

        @Test
        void oddRequestIdIsReplaced() {
            String id = getMe(StubService.GOOD_TOKEN).header("X-Request-Id", "<script>").exchange()
                    .returnResult(String.class).getResponseHeaders().getFirst("X-Request-Id");
            assertThat(id).isNotEqualTo("<script>").matches("[0-9a-f-]{36}");
        }

        @Test
        void requestIdIsAddedEvenOnErrors() {
            getMe(null).exchange().expectHeader().exists("X-Request-Id");
        }

        @Test
        void clientCannotFakeItsIp() {
            getMe(StubService.GOOD_TOKEN).header("X-Forwarded-For", "1.2.3.4").exchange().expectStatus().isOk();
            String forwarded = STUB.receivedAt("/identity/me").get(0).headers().getFirst("X-Forwarded-For");
            assertThat(forwarded).isNotNull().doesNotContain("1.2.3.4").contains("127.0.0.1");
        }
    }

    @Nested
    class RateLimit {
        @Test
        void tooManyLoginsGet429UntilTheBucketRefills() {
            for (int i = 0; i < 3; i++) {
                client.post().uri("/api/v1/identity/auth/login").exchange().expectStatus().isOk();
            }
            client.post().uri("/api/v1/identity/auth/login").exchange()
                    .expectStatus().isEqualTo(429)
                    .expectHeader().valueEquals(HttpHeaders.RETRY_AFTER, "20")
                    .expectBody().jsonPath("$.code").isEqualTo(2001);
            assertThat(STUB.receivedAt("/identity/auth/login")).hasSize(3);

            CLOCK.advance(Duration.ofSeconds(20));
            client.post().uri("/api/v1/identity/auth/login").exchange().expectStatus().isOk();
        }

        @Test
        void loginLimitDoesNotTouchOtherCalls() {
            for (int i = 0; i < 4; i++) {
                client.post().uri("/api/v1/identity/auth/login").exchange();
            }
            getMe(StubService.GOOD_TOKEN).exchange().expectStatus().isOk();
        }
    }

    @Nested
    class Failures {
        @Test
        void serviceThatIsDownGives503() {
            client.get().uri("/api/v1/down/anything")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + StubService.GOOD_TOKEN)
                    .exchange()
                    .expectStatus().isEqualTo(503)
                    .expectBody().jsonPath("$.code").isEqualTo(2002);
        }

        @Test
        void slowServiceGives504() {
            client.get().uri("/api/v1/identity/slow")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + StubService.GOOD_TOKEN)
                    .exchange()
                    .expectStatus().isEqualTo(504)
                    .expectBody().jsonPath("$.code").isEqualTo(2003);
        }
    }

    @Nested
    class Cors {
        @Test
        void preflightFromTheFrontendNeedsNoToken() {
            client.method(HttpMethod.OPTIONS).uri("/api/v1/identity/me")
                    .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                    .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                    .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization")
                    .exchange()
                    .expectStatus().isOk()
                    .expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173");
            assertThat(STUB.received()).isEmpty();
        }

        @Test
        void otherOriginsAreRefused() {
            client.method(HttpMethod.OPTIONS).uri("/api/v1/identity/me")
                    .header(HttpHeaders.ORIGIN, "http://evil.example")
                    .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                    .exchange()
                    .expectStatus().isForbidden();
        }
    }
}
