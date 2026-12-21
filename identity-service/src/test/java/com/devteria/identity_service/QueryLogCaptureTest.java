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

import com.devteria.identity_service.querylog.QueryEvent;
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
        "spring.datasource.url=jdbc:h2:mem:querylogtest;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE;MODE=MySQL"
})
@AutoConfigureMockMvc
class QueryLogCaptureTest {

    @TestConfiguration
    static class SinkConfig {
        static final List<QueryEvent> SENT = new ArrayList<>();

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

    List<QueryEvent> sent() {
        shipper.flush();
        synchronized (SinkConfig.SENT) {
            return List.copyOf(SinkConfig.SENT);
        }
    }

    @Test
    void requestQueriesCarryTheRequestAndTheirValues() throws Exception {
        int status = mvc.perform(post("/auth/login").header("X-Request-Id", "req-login-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"nobody\",\"password\":\"whatever\"}"))
                .andReturn().getResponse().getStatus();
        assertThat(status).isGreaterThanOrEqualTo(400); // wrong login

        List<QueryEvent> events = sent().stream().filter(e -> "req-login-1".equals(e.requestId())).toList();
        assertThat(events).isNotEmpty();
        QueryEvent lookup = events.stream().filter(e -> e.sql().toLowerCase().replace("\"", "").contains("from users")).findFirst()
                .orElseThrow();
        assertThat(lookup.source()).isEqualTo("REQUEST");
        assertThat(lookup.service()).isEqualTo("identity-service");
        assertThat(lookup.httpMethod()).isEqualTo("POST");
        assertThat(lookup.path()).isEqualTo("/auth/login");
        assertThat(lookup.pathPattern()).isEqualTo("/auth/login");
        assertThat(lookup.httpStatus()).isEqualTo(status);
        assertThat(lookup.params()).contains(new QueryEvent.Param("string", "nobody"));
        assertThat(lookup.success()).isTrue();
    }

    @Test
    void loggedInUserAndMatchedPatternAreRecorded() throws Exception {
        String body = mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"admin\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String token = json.readTree(body).get("result").get("token").asText();

        mvc.perform(get("/me").header("Authorization", "Bearer " + token).header("X-Request-Id", "req-me-1"))
                .andExpect(status().isOk());

        List<QueryEvent> me = sent().stream().filter(e -> "req-me-1".equals(e.requestId())).toList();
        assertThat(me).isNotEmpty().allSatisfy(e -> {
            assertThat(e.username()).isEqualTo("admin");
            assertThat(e.pathPattern()).isEqualTo("/me");
            assertThat(e.httpStatus()).isEqualTo(200);
        });
    }

    @Test
    void queriesOutsideARequestAreNamedAfterTheirCaller() throws Exception {
        Thread worker = new Thread(() -> userRepository.count(), "worker-1");
        worker.start();
        worker.join();

        QueryEvent event = sent().stream().filter(e -> "worker-1".equals(e.thread())).findFirst().orElseThrow();
        assertThat(event.source()).isEqualTo("BACKGROUND");
        assertThat(event.apiName()).isEqualTo("background.queryLogCaptureTest.queriesOutsideARequestAreNamedAfterTheirCaller");
        assertThat(event.requestId()).isNull();
    }
}
