package com.devteria.report_service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

@SpringBootTest
@AutoConfigureMockMvc
class ReportServiceTest {
    static final String ADMIN = "Bearer admin-token";
    static final String KEY = "test-service-key-0123456789abcdef";

    record Call(String pathAndQuery, Headers headers) {
    }

    /** Path → JSON of "result"; no entry → 500. */
    static final Map<String, String> ANSWERS = new ConcurrentHashMap<>();
    static final List<Call> CALLS = new CopyOnWriteArrayList<>();
    /** Stands in for the identity service. */
    static final HttpServer IDENTITY = start();

    @DynamicPropertySource
    static void services(DynamicPropertyRegistry registry) {
        String url = "http://localhost:" + IDENTITY.getAddress().getPort() + "/identity";
        registry.add("app.identity-uri", () -> url);
        registry.add("app.finance-uri", () -> url + "/internal/finance");
    }

    @AfterAll
    static void stop() {
        IDENTITY.stop(0);
    }

    @Autowired
    MockMvc mvc;

    @BeforeEach
    void data() {
        CALLS.clear();
        ANSWERS.clear();
        ANSWERS.put("reports/classes", """
                [{"classId":"c1","className":"Toán 9A","subjectName":"Toán","teacherName":"Cô Hoa","status":"ACTIVE",
                  "maxStudents":20,"trial":1,"active":2,"onHold":4},
                 {"classId":"c2","className":"Lý 9B","subjectName":"Lý","teacherName":"Thầy Nam","status":"UPCOMING",
                  "maxStudents":1,"trial":0,"active":2,"onHold":0}]""");
        ANSWERS.put("reports/attendance", """
                [{"classId":"c1","className":"Toán 9A","studentId":"s1","studentCode":"HS00001","studentName":"An","status":"PRESENT","count":2},
                 {"classId":"c2","className":"Lý 9B","studentId":"s1","studentCode":"HS00001","studentName":"An","status":"LATE","count":1},
                 {"classId":"c1","className":"Toán 9A","studentId":"s2","studentCode":"HS00002","studentName":"Bình","status":"ABSENT_NOTIFIED","count":1}]""");
        ANSWERS.put("reports/teaching", """
                [{"teacherId":"t2","fullName":"Nam","doneSessions":0},{"teacherId":"t1","fullName":"Hoa","doneSessions":7}]""");
        // An: new, moved from Lý to Toán in the month. Bình: left. Chi: left one class, still in another. Dũng: long gone.
        ANSWERS.put("reports/enrollments", """
                [{"studentId":"s1","studentCode":"HS1","studentName":"An","className":"Lý 9B","status":"LEFT","joinedAt":"2026-12-02","leftAt":"2026-12-10"},
                 {"studentId":"s1","studentCode":"HS1","studentName":"An","className":"Toán 9A","status":"ACTIVE","joinedAt":"2026-12-10"},
                 {"studentId":"s2","studentCode":"HS2","studentName":"Bình","className":"Toán 9A","status":"LEFT","joinedAt":"2026-09-01","leftAt":"2026-12-15"},
                 {"studentId":"s3","studentCode":"HS3","studentName":"Chi","className":"Toán 9A","status":"LEFT","joinedAt":"2026-09-01","leftAt":"2026-12-15"},
                 {"studentId":"s3","studentCode":"HS3","studentName":"Chi","className":"Lý 9B","status":"ON_HOLD","joinedAt":"2026-09-01"},
                 {"studentId":"s4","studentCode":"HS4","studentName":"Dũng","className":"Lý 9B","status":"LEFT","joinedAt":"2026-09-01","leftAt":"2026-10-01"}]""");
        ANSWERS.put("finance/revenue", """
                {"month":"2026-12","billed":3000000,"collected":1200000,"outstanding":1800000,
                 "classes":[{"classId":"c1","className":"Toán 9A","billed":3000000}]}""");
        ANSWERS.put("finance/debts", """
                {"items":[{"id":"i1","code":"PT00001","studentId":"s1","studentCode":"HS00001","studentName":"An","period":"2026-12",
                  "total":2000000,"amountDue":2000000,"paidAmount":200000,"remaining":1800000,"dueDate":"2026-12-20","status":"PARTIAL"}],
                 "total":1800000,"count":1}""");
    }

    @Nested
    class Access {
        @Test
        void onlyAnActiveAdmin() throws Exception {
            mvc.perform(get("/classes")).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(1007));
            as("Bearer expired", get("/classes")).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(1007));
            as("Bearer locked", get("/classes")).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(1010));
            as("Bearer teacher", get("/classes")).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value(1006));
            as("Bearer family", get("/debts/export")).andExpect(status().isForbidden());
            as("Bearer new-admin", get("/classes")).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value(1012));
            assertThat(CALLS).noneMatch(c -> c.pathAndQuery().contains("/internal/"));
        }

        @Test
        void asksWithTheServiceKeyInTheAdminsName() throws Exception {
            admin(get("/classes").header("X-Request-Id", "req-1")).andExpect(status().isOk());
            Headers sent = CALLS.stream().filter(c -> c.pathAndQuery().contains("/internal/")).findFirst().orElseThrow().headers();
            assertThat(sent.getFirst("X-Service-Key")).isEqualTo(KEY);
            assertThat(sent.getFirst("X-On-Behalf-Of")).isEqualTo("admin");
            assertThat(sent.getFirst("X-Request-Id")).isEqualTo("req-1");
            assertThat(sent.getFirst(HttpHeaders.AUTHORIZATION)).isNull();
        }

        @Test
        void aServiceThatIsDownIs503() throws Exception {
            ANSWERS.remove("finance/revenue");
            admin(get("/revenue?month=2026-12")).andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.code").value(4001));
            admin(get("/classes")).andExpect(status().isOk());
        }
    }

    @Nested
    class Reports {
        @Test
        void seats() throws Exception {
            admin(get("/classes")).andExpect(jsonPath("$.code").value(1000))
                    .andExpect(jsonPath("$.result.classes[0].className").value("Lý 9B"))
                    .andExpect(jsonPath("$.result.classes[0].free").value(0)) // over-full is not negative
                    .andExpect(jsonPath("$.result.classes[1].seated").value(3)) // on hold frees the seat
                    .andExpect(jsonPath("$.result.classes[1].free").value(17))
                    .andExpect(jsonPath("$.result.seated").value(5))
                    .andExpect(jsonPath("$.result.capacity").value(21));
        }

        @Test
        void attendance() throws Exception {
            admin(get("/attendance?from=2026-12-01&to=2026-12-31").param("classId", "a&to=2000-01-01 ế"))
                    .andExpect(jsonPath("$.result.classes[1].name").value("Toán 9A"))
                    .andExpect(jsonPath("$.result.classes[1].counts.total").value(3))
                    .andExpect(jsonPath("$.result.classes[1].counts.rate").value(66.7))
                    .andExpect(jsonPath("$.result.students[0].detail").value("HS00001"))
                    .andExpect(jsonPath("$.result.students[0].counts.rate").value(100.0))
                    .andExpect(jsonPath("$.result.students[0].counts.late").value(1))
                    .andExpect(jsonPath("$.result.students[1].counts.absentNotified").value(1));
            // The class filter stays one value; it can't add or replace parameters.
            assertThat(CALLS.get(CALLS.size() - 1).pathAndQuery())
                    .endsWith("?from=2026-12-01&to=2026-12-31&classId=a%26to%3D2000-01-01%20%E1%BA%BF");
            admin(get("/attendance?from=2026-12-31&to=2026-12-01")).andExpect(jsonPath("$.code").value(1036));
            admin(get("/attendance?from=2026-12-31")).andExpect(jsonPath("$.code").value(9998));
        }

        @Test
        void newAndLeftStudents() throws Exception {
            admin(get("/students?month=2026-12"))
                    .andExpect(jsonPath("$.result.newStudents.length()").value(1))
                    .andExpect(jsonPath("$.result.newStudents[0].studentName").value("An"))
                    .andExpect(jsonPath("$.result.newStudents[0].date").value("2026-12-02"))
                    .andExpect(jsonPath("$.result.newStudents[0].classes").value("Lý 9B, Toán 9A"))
                    .andExpect(jsonPath("$.result.leftStudents.length()").value(1)) // not Chi: still in a class
                    .andExpect(jsonPath("$.result.leftStudents[0].studentName").value("Bình"));
        }

        @Test
        void teachingRevenueAndBadInput() throws Exception {
            admin(get("/teaching?month=2026-12")).andExpect(jsonPath("$.result.teachers[0].fullName").value("Hoa"))
                    .andExpect(jsonPath("$.result.teachers[0].doneSessions").value(7));
            admin(get("/revenue?month=2026-12")).andExpect(jsonPath("$.result.outstanding").value(1_800_000));
            admin(get("/revenue?month=12-2026")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value(9998));
            admin(post("/revenue")).andExpect(status().isMethodNotAllowed());
            admin(get("/nothing/here/at-all")).andExpect(status().isNotFound());
        }
    }

    @Nested
    class Excel {
        @Test
        void everyReportOpens() throws Exception {
            try (Workbook book = xlsx("revenue?month=2026-12", "doanh-thu-2026-12.xlsx")) {
                Sheet s = book.getSheet("Doanh thu");
                assertThat(s.getRow(1).getCell(1).getNumericCellValue()).isEqualTo(3_000_000);
                assertThat(s.getRow(2).getCell(1).getNumericCellValue()).isEqualTo(1_200_000);
                assertThat(s.getRow(3).getCell(1).getNumericCellValue()).isEqualTo(1_800_000);
                assertThat(book.getSheet("Theo lớp").getRow(1).getCell(0).getStringCellValue()).isEqualTo("Toán 9A");
            }
            try (Workbook book = xlsx("debts?month=2026-12", "cong-no-2026-12.xlsx")) {
                Sheet s = book.getSheet("Công nợ");
                assertThat(s.getLastRowNum()).isEqualTo(2); // header, An, total
                assertThat(s.getRow(1).getCell(2).getStringCellValue()).isEqualTo("An");
                assertThat(s.getRow(1).getCell(7).getLocalDateTimeCellValue().toLocalDate()).hasToString("2026-12-20");
                assertThat(s.getRow(2).getCell(6).getNumericCellValue()).isEqualTo(1_800_000);
            }
            assertThat(CALLS.get(CALLS.size() - 1).pathAndQuery()).endsWith("finance/debts?period=2026-12");
            try (Workbook book = xlsx("classes", "si-so-lop.xlsx")) {
                assertThat(book.getSheet("Sĩ số lớp").getRow(2).getCell(9).getNumericCellValue()).isEqualTo(17);
            }
            try (Workbook book = xlsx("students?month=2026-12", "hoc-sinh-moi-nghi-2026-12.xlsx")) {
                assertThat(book.getSheet("Học sinh mới").getLastRowNum()).isEqualTo(1);
                assertThat(book.getSheet("Học sinh nghỉ").getLastRowNum()).isEqualTo(1);
            }
            try (Workbook book = xlsx("attendance?from=2026-12-01&to=2026-12-31", "chuyen-can-2026-12-01-2026-12-31.xlsx")) {
                assertThat(book.getSheet("Theo học sinh").getRow(1).getCell(0).getStringCellValue()).isEqualTo("HS00001 An");
            }
            try (Workbook book = xlsx("teaching?month=2026-12", "so-buoi-day-2026-12.xlsx")) {
                assertThat(book.getSheet("Số buổi dạy").getRow(1).getCell(1).getNumericCellValue()).isEqualTo(7);
            }
        }

        @Test
        void unknownReportOrMissingMonth() throws Exception {
            admin(get("/nope/export")).andExpect(jsonPath("$.code").value(1092));
            admin(get("/revenue/export")).andExpect(jsonPath("$.code").value(9998));
            admin(get("/attendance/export")).andExpect(jsonPath("$.code").value(9998));
        }

        private Workbook xlsx(String report, String fileName) throws Exception {
            String[] parts = report.split("\\?");
            byte[] bytes = admin(get("/" + parts[0] + "/export" + (parts.length > 1 ? "?" + parts[1] : "")))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Content-Disposition", Matchers.containsString(fileName)))
                    .andReturn().getResponse().getContentAsByteArray();
            return new XSSFWorkbook(new ByteArrayInputStream(bytes));
        }
    }

    private ResultActions admin(MockHttpServletRequestBuilder request) throws Exception {
        return as(ADMIN, request);
    }

    private ResultActions as(String authorization, MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.header(HttpHeaders.AUTHORIZATION, authorization));
    }

    private static HttpServer start() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext("/identity/me", exchange -> {
                CALLS.add(new Call(exchange.getRequestURI().toString(), exchange.getRequestHeaders()));
                switch (String.valueOf(exchange.getRequestHeaders().getFirst(HttpHeaders.AUTHORIZATION))) {
                    case ADMIN -> user(exchange, "ADMIN", false);
                    case "Bearer new-admin" -> user(exchange, "ADMIN", true);
                    case "Bearer teacher" -> user(exchange, "TEACHER", false);
                    case "Bearer family" -> user(exchange, "FAMILY", false);
                    case "Bearer locked" -> answer(exchange, 401, "{\"code\":1010,\"message\":\"locked\"}");
                    default -> answer(exchange, 401, "{\"code\":1007,\"message\":\"login\"}");
                }
            });
            server.createContext("/identity/internal/", exchange -> {
                CALLS.add(new Call(exchange.getRequestURI().toString(), exchange.getRequestHeaders()));
                String result = ANSWERS.get(exchange.getRequestURI().getPath().substring("/identity/internal/".length()));
                if (result == null) {
                    answer(exchange, 500, "{\"code\":9999}");
                } else {
                    answer(exchange, 200, "{\"code\":1000,\"result\":" + result + "}");
                }
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void user(HttpExchange exchange, String role, boolean mustChange) throws IOException {
        answer(exchange, 200, "{\"code\":1000,\"result\":{\"username\":\"admin\",\"role\":\"" + role
                + "\",\"mustChangePassword\":" + mustChange + "}}");
    }

    private static void answer(HttpExchange exchange, int status, String json) throws IOException {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
    }
}
