package com.devteria.identity_service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.devteria.identity_service.querylog.RequestEvent;
import com.devteria.identity_service.querylog.QueryLogShipper;
import com.devteria.identity_service.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Query capture for the log service (querylog package), with capture on and the HTTP sink replaced by a list.
 * Own H2 database, so its context does not share tables with the acceptance tests.
 */
@SpringBootTest(properties = {
        "app.query-log.enabled=true",
        "app.query-log.flush-interval=1h", // the test flushes by hand
        "app.query-log.ignored-apis=GET /me,GET /me/notifications/unread-count",
        "spring.datasource.url=jdbc:h2:mem:querylogtest;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE;MODE=MySQL"
})
@AutoConfigureMockMvc
class QueryLogCaptureTest {

    @TestConfiguration
    static class SinkConfig {
        static final List<RequestEvent> SENT = new ArrayList<>();

        @Bean
        @Primary
        QueryLogShipper.Sink memorySink() {
            return batch -> {
                synchronized (SENT) {
                    SENT.addAll(batch);
                }
            };
        }
    }

    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper json;
    @Autowired
    QueryLogShipper shipper;
    @Autowired
    UserRepository userRepository;

    @BeforeEach
    void clear() {
        shipper.flush();
        synchronized (SinkConfig.SENT) {
            SinkConfig.SENT.clear();
        }
    }

    List<RequestEvent> sent() {
        shipper.flush();
        synchronized (SinkConfig.SENT) {
            return List.copyOf(SinkConfig.SENT);
        }
    }

    @Test
    void oneRequestIsOneRecordWithItsValues() throws Exception {
        int status = mvc.perform(post("/auth/login").header("X-Request-Id", "req-login-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"nobody\",\"password\":\"whatever\"}"))
                .andReturn().getResponse().getStatus();
        assertThat(status).isGreaterThanOrEqualTo(400); // wrong login

        assertThat(sent()).singleElement().satisfies(e -> {
            assertThat(e.service()).isEqualTo("identity-service");
            assertThat(e.requestId()).isEqualTo("req-login-1");
            assertThat(e.httpMethod()).isEqualTo("POST");
            assertThat(e.path()).isEqualTo("/auth/login");
            assertThat(e.pathPattern()).isEqualTo("/auth/login");
            assertThat(e.httpStatus()).isEqualTo(status);
            assertThat(e.queries()).anySatisfy(q -> {
                assertThat(q.sql().toLowerCase().replace("\"", "")).contains("from users");
                assertThat(q.params()).contains(new RequestEvent.Param("string", "nobody"));
                assertThat(q.success()).isTrue();
            });
        });
    }

    @Test
    void onlyWhatTheUserDoesIsRecordedWithoutTheTokenChecks() throws Exception {
        String body = mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"admin\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String bearer = "Bearer " + json.readTree(body).get("result").get("token").asText();
        clear();

        mvc.perform(post("/me/change-password").header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"admin\",\"newPassword\":\"Admin@12345\"}"))
                .andExpect(status().isOk());
        mvc.perform(get("/me").header("Authorization", bearer)).andExpect(status().isOk());
        mvc.perform(get("/me/notifications/unread-count").header("Authorization", bearer)).andExpect(status().isOk());
        mvc.perform(get("/admin/users").header("Authorization", bearer)).andExpect(status().isOk());

        List<RequestEvent> events = sent();
        assertThat(events).extracting(RequestEvent::pathPattern)
                .containsExactly("/me/change-password", "/admin/users");
        assertThat(events).allSatisfy(e -> {
            assertThat(e.username()).isEqualTo("admin");
            assertThat(e.queries()).isNotEmpty()
                    .noneMatch(q -> q.sql().toLowerCase().contains("invalidated"));
        });
        assertThat(events.get(0).queries()).anyMatch(q -> q.sql().toLowerCase().startsWith("update"));
    }

    @Test
    void callsMadeForTheLogScreenAreNotLogged() throws Exception {
        mvc.perform(post("/auth/login").header("X-Request-Id", "req-off").header("X-Query-Log", "off")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"nobody\",\"password\":\"whatever\"}"));
        assertThat(sent()).noneMatch(e -> "/auth/login".equals(e.path()));
    }

    @Test
    void queriesOutsideARequestAreNotRecorded() throws Exception {
        Thread worker = new Thread(() -> userRepository.count(), "worker-1");
        worker.start();
        worker.join();
        assertThat(sent()).isEmpty();
    }
}
