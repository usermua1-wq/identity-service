package com.devteria.finance_service;

import com.devteria.finance_service.entity.Invoice;
import com.devteria.finance_service.enums.InvoiceStatus;
import com.devteria.finance_service.outbox.OutboxRepository;
import com.devteria.finance_service.outbox.OutboxSender;
import com.devteria.finance_service.repository.*;
import com.devteria.finance_service.service.InvoiceOverdueTask;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.StreamSupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The whole service on H2 behind MockMvc, with FakeIdentity for the identity service. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(FinanceTestBase.ClockConfig.class)
abstract class FinanceTestBase {
    static final FakeIdentity IDENTITY = new FakeIdentity();
    static final String ADMIN = "admin";

    @TestConfiguration
    static class ClockConfig {
        @Bean
        @Primary
        MutableClock testClock() {
            return new MutableClock(Instant.EPOCH);
        }
    }

    @DynamicPropertySource
    static void identity(DynamicPropertyRegistry registry) {
        registry.add("app.identity-uri", IDENTITY::uri);
    }

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired MutableClock clock;
    @Autowired InvoiceOverdueTask overdueTask;
    @Autowired OutboxSender outboxSender;
    @Autowired OutboxRepository outboxRepository;
    @Autowired PaymentRepository paymentRepository;
    @Autowired InvoiceRepository invoiceRepository;
    @Autowired FeePlanRepository feePlanRepository;

    @BeforeEach
    void cleanAll() {
        IDENTITY.reset();
        outboxRepository.deleteAll();
        paymentRepository.deleteAll();
        invoiceRepository.deleteAll();
        feePlanRepository.deleteAll();
        clock.set("2026-12-11", "09:00");
    }

    /** Sends the request as this user (a token is the username; null: without one). */
    ResultActions send(MockHttpServletRequestBuilder request, String user, Object body) throws Exception {
        if (user != null) {
            request.header("Authorization", "Bearer " + user);
        }
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body));
        }
        return mockMvc.perform(request);
    }

    JsonNode json(ResultActions actions) throws Exception {
        return objectMapper.readTree(actions.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    JsonNode result(ResultActions actions) throws Exception {
        return json(actions.andExpect(status().isOk())).get("result");
    }

    /** Called by another service, with the shared key. */
    JsonNode internal(String url) throws Exception {
        return result(mockMvc.perform(get(url).header("X-Service-Key", FakeIdentity.KEY)));
    }

    void feePlan(String clazz, String type, long price, String from) throws Exception {
        result(send(post("/admin/classes/" + clazz + "/fee-plans"), ADMIN,
                Map.of("type", type, "unitPrice", price, "effectiveFrom", from)));
    }

    JsonNode generate(String period) throws Exception {
        return result(send(post("/admin/invoices/generate"), ADMIN, Map.of("period", period)));
    }

    int issueAll(String period) throws Exception {
        return result(send(post("/admin/invoices/issue-all"), ADMIN, Map.of("period", period))).at("/issued").asInt();
    }

    ResultActions pay(String invoice, long amount) throws Exception {
        return send(post("/admin/invoices/" + invoice + "/payments"), ADMIN, Map.of("amount", amount, "method", "CASH"));
    }

    List<JsonNode> invoicesOf(String student) throws Exception {
        return stream(result(send(get("/admin/invoices").param("size", "100"), ADMIN, null)).at("/items"))
                .filter(i -> i.at("/studentId").asText().equals(student) && !i.at("/status").asText().equals("VOID"))
                .toList();
    }

    /** The student's (not voided) invoice of that month, with lines. */
    JsonNode onlyInvoice(String student, String period) throws Exception {
        List<JsonNode> mine = invoicesOf(student).stream().filter(i -> i.at("/period").asText().equals(period)).toList();
        assertThat(mine).as("invoices of %s for %s", student, period).hasSize(1);
        return result(send(get("/admin/invoices/" + mine.get(0).at("/id").asText()), ADMIN, null));
    }

    static JsonNode line(JsonNode invoice, String className) {
        return lines(invoice, "CHARGE").stream().filter(l -> l.at("/className").asText().equals(className))
                .findFirst().orElseThrow();
    }

    static List<JsonNode> lines(JsonNode invoice, String kind) {
        return stream(invoice.at("/lines")).filter(l -> l.at("/kind").asText().equals(kind)).toList();
    }

    static java.util.stream.Stream<JsonNode> stream(JsonNode array) {
        return StreamSupport.stream(array.spliterator(), false);
    }

    /** An issued December invoice of a new student, straight into the database. */
    Invoice issuedInvoice(long amount, LocalDate dueDate) {
        return invoiceRepository.save(Invoice.builder().code("PT%05d".formatted(invoiceRepository.count() + 1))
                .studentId(IDENTITY.student("Học sinh")).period("2026-12").total(amount).amountDue(amount)
                .dueDate(dueDate).status(InvoiceStatus.ISSUED).issuedAt(clock.instant()).build());
    }
}
