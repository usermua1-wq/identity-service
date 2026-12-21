package com.devteria.log_service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.devteria.log_service.ingest.RetentionJob;
import com.devteria.log_service.repository.QueryLogRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;

@SpringBootTest
@AutoConfigureMockMvc
class LogServiceTest {
    static final String KEY = "test-ingest-key";
    static final String ADMIN = "Bearer admin-token";
    static final String TEACHER = "Bearer teacher-token";

    /** Stands in for the identity service's GET /identity/me. */
    static final HttpServer IDENTITY = startIdentity();

    @DynamicPropertySource
    static void identity(DynamicPropertyRegistry registry) {
        registry.add("app.identity-me-uri",
                () -> "http://localhost:" + IDENTITY.getAddress().getPort() + "/identity/me");
    }

    @AfterAll
    static void stop() {
        IDENTITY.stop(0);
    }

    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper json;
    @Autowired
    QueryLogRepository repository;
    @Autowired
    RetentionJob retentionJob;

    @BeforeEach
    void clean() {
        repository.deleteAll();
    }

    // ---- helpers ----

    static HttpServer startIdentity() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext("/identity/me", exchange -> {
                String auth = exchange.getRequestHeaders().getFirst("Authorization");
                int status;
                String body;
                if (ADMIN.equals(auth)) {
                    status = 200;
                    body = "{\"code\":1000,\"result\":{\"username\":\"admin\",\"role\":\"ADMIN\"}}";
                } else if (TEACHER.equals(auth)) {
                    status = 200;
                    body = "{\"code\":1000,\"result\":{\"username\":\"0903000001\",\"role\":\"TEACHER\"}}";
                } else {
                    status = 401;
                    body = "{\"code\":1007,\"message\":\"Unauthenticated\"}";
                }
                byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(status, bytes.length);
                exchange.getResponseBody().write(bytes);
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    static Map<String, Object> event(String sql, List<Map<String, Object>> params, Object... more) {
        Map<String, Object> e = new java.util.LinkedHashMap<>();
        e.put("service", "identity-service");
        e.put("occurredAt", "2026-12-21T08:00:00Z");
        e.put("durationMs", 3);
        e.put("success", true);
        e.put("sql", sql);
        e.put("params", params);
        e.put("source", "REQUEST");
        for (int i = 0; i + 1 < more.length; i += 2) {
            e.put((String) more[i], more[i + 1]);
        }
        return e;
    }

    static Map<String, Object> p(String type, Object value) {
        Map<String, Object> m = new java.util.HashMap<>();
        m.put("type", type);
        m.put("value", value);
        return m;
    }

    ResultActions ingest(String key, List<?> events) throws Exception {
        var request = post("/internal/queries").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(events));
        if (key != null) {
            request.header("X-Ingest-Key", key);
        }
        return mvc.perform(request);
    }

    JsonNode search(String query) throws Exception {
        String body = mvc.perform(get("/queries?" + query).header("Authorization", ADMIN))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return json.readTree(body).get("result");
    }

    void seed() throws Exception {
        ingest(KEY, List.of(
                event("select u1_0.id,u1_0.username from users u1_0 where u1_0.username=?",
                        List.of(p("string", "admin")),
                        "httpMethod", "POST", "path", "/auth/login", "pathPattern", "/auth/login",
                        "httpStatus", 200, "requestId", "req-1"),
                event("update users set failed_login_count=?,password_hash=? where id=?",
                        List.of(p("number", "0"), p("string", "$2a$10$secret"), p("string", "u-1")),
                        "httpMethod", "POST", "path", "/auth/login", "pathPattern", "/auth/login",
                        "httpStatus", 200, "requestId", "req-1"),
                event("select c1_0.id from classes c1_0 where c1_0.closed=? limit ?,?",
                        List.of(p("boolean", "false"), p("number", "0"), p("number", "20")),
                        "httpMethod", "GET", "path", "/admin/classes", "pathPattern", "/admin/classes",
                        "httpStatus", 200, "requestId", "req-2", "username", "admin", "durationMs", 250),
                event("insert into sessions (class_id,session_date) values (?,?)",
                        List.of(p("number", "7"), p("date", "2026-12-22")),
                        "httpMethod", "POST", "path", "/admin/classes/7/close",
                        "pathPattern", "/admin/classes/{classId}/close", "httpStatus", 500, "requestId", "req-3",
                        "username", "admin", "success", false, "error", "Duplicate entry"),
                event("select s1_0.id from sessions s1_0 where s1_0.session_date>=?",
                        List.of(p("date", "2026-12-21")),
                        "source", "JOB", "apiName", "job.sessionJobs.generate", "thread", "scheduling-1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.accepted").value(5));
    }

    // ---- tests ----

    @Nested
    class Ingest {
        @Test
        void wrongOrMissingKeyIsRejected() throws Exception {
            ingest(null, List.of(event("select 1", List.of()))).andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value(3001));
            ingest("nope", List.of(event("select 1", List.of()))).andExpect(status().isUnauthorized());
            assertThat(repository.count()).isZero();
        }

        @Test
        void storesPrettySqlWithNamedParamsAndApiName() throws Exception {
            seed();
            JsonNode items = search("api=auth.login").get("items");
            assertThat(items).hasSize(2);
            long id = items.get(1).get("id").asLong(); // oldest last; same time → by id desc
            String body = mvc.perform(get("/queries/" + id).header("Authorization", ADMIN))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
            JsonNode detail = json.readTree(body).get("result");
            assertThat(detail.get("prettySql").asText()).isEqualTo("""
                    SELECT
                        u1_0.id,
                        u1_0.username
                    FROM users u1_0
                    WHERE u1_0.username = 'admin'  --[username]""");
            assertThat(detail.get("summary").get("apiName").asText()).isEqualTo("auth.login");
            assertThat(detail.get("summary").get("tables").get(0).asText()).isEqualTo("users");
            assertThat(detail.get("params").get(0).get("name").asText()).isEqualTo("username");
        }

        @Test
        void maskedParamsAreNeverStored() throws Exception {
            seed();
            var row = repository.findAll().stream().filter(q -> q.getStatementType().equals("UPDATE")).findFirst()
                    .orElseThrow();
            assertThat(row.getPrettySql()).contains("password_hash = '***'  --[password_hash]")
                    .doesNotContain("$2a$10$secret");
            assertThat(row.getParamsJson()).doesNotContain("$2a$10$secret").contains("***");
        }

        @Test
        void tooManyInOneBatch() throws Exception {
            List<Map<String, Object>> many = java.util.stream.IntStream.range(0, 1001)
                    .mapToObj(i -> event("select 1", List.of())).toList();
            ingest(KEY, many).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value(3004));
        }
    }

    @Nested
    class Search {
        @Test
        void apiPrefixNarrowsStepByStep() throws Exception {
            seed();
            assertThat(search("api=admin").get("totalElements").asInt()).isEqualTo(2);
            assertThat(search("api=admin.classes").get("totalElements").asInt()).isEqualTo(2);
            assertThat(search("api=admin.classes.list").get("totalElements").asInt()).isEqualTo(1);
            assertThat(search("api=admin.classes.close").get("totalElements").asInt()).isEqualTo(1);
            assertThat(search("api=admin.class").get("totalElements").asInt()).isZero(); // whole parts only
            assertThat(search("api=job").get("totalElements").asInt()).isEqualTo(1);
        }

        @Test
        void otherFiltersCombine() throws Exception {
            seed();
            assertThat(search("service=identity-service").get("totalElements").asInt()).isEqualTo(5);
            assertThat(search("service=other").get("totalElements").asInt()).isZero();
            assertThat(search("requestId=req-1").get("totalElements").asInt()).isEqualTo(2);
            assertThat(search("table=sessions").get("totalElements").asInt()).isEqualTo(2);
            assertThat(search("table=sessions&source=JOB").get("totalElements").asInt()).isEqualTo(1);
            assertThat(search("statementType=update").get("totalElements").asInt()).isEqualTo(1);
            assertThat(search("httpMethod=get&username=admin").get("totalElements").asInt()).isEqualTo(1);
            assertThat(search("minDurationMs=100").get("totalElements").asInt()).isEqualTo(1);
            assertThat(search("success=false").get("items").get(0).get("error").asText())
                    .isEqualTo("Duplicate entry");
            assertThat(search("path=/admin/classes").get("totalElements").asInt()).isEqualTo(2);
            assertThat(search("text=FAILED_LOGIN").get("totalElements").asInt()).isEqualTo(1);
            assertThat(search("text=100%25").get("totalElements").asInt()).isZero(); // % matched literally
            assertThat(search("from=2026-12-21T08:00:01Z").get("totalElements").asInt()).isZero();
            assertThat(search("to=2026-12-21T08:00:01Z").get("totalElements").asInt()).isEqualTo(5);
        }

        @Test
        void derivedNamesForPatternsWithIds() throws Exception {
            seed();
            JsonNode item = search("httpMethod=POST&statementType=INSERT").get("items").get(0);
            assertThat(item.get("apiName").asText()).isEqualTo("admin.classes.close");
            assertThat(item.get("success").asBoolean()).isFalse();
        }

        @Test
        void facetsListWhatWasSeen() throws Exception {
            seed();
            String body = mvc.perform(get("/facets").header("Authorization", ADMIN)).andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
            JsonNode facets = json.readTree(body).get("result");
            assertThat(facets.get("services").get(0).asText()).isEqualTo("identity-service");
            assertThat(facets.get("apis").findValuesAsText("apiName")).containsExactly(
                    "admin.classes.close", "admin.classes.list", "auth.login", "job.sessionJobs.generate");
            assertThat(facets.get("tables").toString()).isEqualTo("[\"classes\",\"sessions\",\"users\"]");
        }

        @Test
        void unknownIdIs404() throws Exception {
            mvc.perform(get("/queries/999999").header("Authorization", ADMIN)).andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value(3003));
        }
    }

    @Nested
    class AdminOnly {
        @Test
        void noTokenIs401() throws Exception {
            mvc.perform(get("/queries")).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(1007));
        }

        @Test
        void tokenTheIdentityServiceRejectsIs401() throws Exception {
            mvc.perform(get("/queries").header("Authorization", "Bearer expired"))
                    .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(1007));
        }

        @Test
        void otherRolesAre403() throws Exception {
            mvc.perform(get("/facets").header("Authorization", TEACHER)).andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value(1006));
        }
    }

    @Test
    void retentionDeletesOldRows() throws Exception {
        Instant now = Instant.now();
        ingest(KEY, List.of(
                event("select 1", List.of(), "occurredAt", now.minus(java.time.Duration.ofDays(8)).toString()),
                event("select 2", List.of(), "occurredAt", now.minus(java.time.Duration.ofDays(6)).toString()),
                event("select 3", List.of(), "occurredAt", now.toString())))
                .andExpect(status().isOk());
        assertThat(retentionJob.purge()).isEqualTo(1); // older than app.retention.days (7)
        assertThat(repository.count()).isEqualTo(2);
    }
}
