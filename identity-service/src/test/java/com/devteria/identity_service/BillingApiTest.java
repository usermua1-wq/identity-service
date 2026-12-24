package com.devteria.identity_service;

import com.devteria.identity_service.entity.User;
import com.devteria.identity_service.enums.Role;
import com.devteria.identity_service.enums.UserStatus;
import com.devteria.identity_service.repository.*;
import com.devteria.identity_service.util.MutableClock;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.StreamSupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Phase 4 (fees) as far as it is in this service: students, classes, sessions, holds and discounts for finance-service,
 * and its audit rows and alerts. The acceptance criteria themselves are in finance-service (Phase4AcceptanceTest).
 * <p>
 * January 2027: "Toán 9A" (Mon-Wed-Fri) has 13 sessions; "Lý 9B" (Tue-Thu) has 8.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(Phase1AcceptanceTest.ClockConfig.class)
@DisplayName("What finance-service reads and reports (/internal/billing)")
class BillingApiTest {

    static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");
    static final String ADMIN = "admin.p4";
    static final String PASSWORD = "Password123";
    static final String START = "2026-12-14";
    static final String END = "2027-05-31";
    static final String SERVICE_KEY = "test-service-key-0123456789abcdef";

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired MutableClock clock;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired UserRepository userRepository;
    @Autowired AuditLogRepository auditLogRepository;
    @Autowired InvalidatedTokenRepository invalidatedTokenRepository;
    @Autowired AnnouncementRecipientRepository announcementRecipientRepository;
    @Autowired AnnouncementRepository announcementRepository;
    @Autowired MessageRepository messageRepository;
    @Autowired ConversationRepository conversationRepository;
    @Autowired AppSettingRepository appSettingRepository;
    @Autowired TestScoreRepository testScoreRepository;
    @Autowired ClassTestRepository classTestRepository;
    @Autowired HomeworkResultRepository homeworkResultRepository;
    @Autowired HomeworkRepository homeworkRepository;
    @Autowired CommentRepository commentRepository;
    @Autowired ProcessedEventRepository processedEventRepository;
    @Autowired EnrollmentHoldRepository enrollmentHoldRepository;
    @Autowired NotificationRepository notificationRepository;
    @Autowired AttendanceRepository attendanceRepository;
    @Autowired AbsenceNoticeRepository absenceNoticeRepository;
    @Autowired SessionRepository sessionRepository;
    @Autowired EnrollmentRepository enrollmentRepository;
    @Autowired AccountStudentRepository accountStudentRepository;
    @Autowired ClassRepository classRepository;
    @Autowired TeachingRegistrationRepository registrationRepository;
    @Autowired TeacherRepository teacherRepository;
    @Autowired StudentRepository studentRepository;
    @Autowired SubjectRepository subjectRepository;
    @Autowired LevelRepository levelRepository;
    @Autowired SchoolRepository schoolRepository;
    String leLoiSchool;
    @Autowired RoomRepository roomRepository;

    String adminToken;
    NewTeacher teacher;
    String math;
    String physics;
    String grade9;
    String room1;
    String room2;
    /** Toán 9A. */
    String mathClass;
    /** Lý 9B. */
    String physicsClass;

    @BeforeEach
    void setUp() throws Exception {
        clock.setInstant(Phase1AcceptanceTest.START);
        clean();
        userRepository.save(User.builder()
                .username(ADMIN)
                .passwordHash(passwordEncoder.encode(PASSWORD))
                .role(Role.ADMIN)
                .status(UserStatus.ACTIVE)
                .build());
        adminToken = loginToken(ADMIN, PASSWORD);
        math = id(send(post("/admin/subjects"), adminToken, Map.of("name", "Toán")));
        physics = id(send(post("/admin/subjects"), adminToken, Map.of("name", "Vật lý")));
        grade9 = id(send(post("/admin/levels"), adminToken, Map.of("name", "Lớp 9")));
        leLoiSchool = id(send(post("/admin/schools"), adminToken, Map.of("name", "THCS Lê Lợi")));
        room1 = id(send(post("/admin/rooms"), adminToken, Map.of("name", "P101", "capacity", 20)));
        room2 = id(send(post("/admin/rooms"), adminToken, Map.of("name", "P102", "capacity", 20)));
        JsonNode created = result(send(post("/admin/teachers"), adminToken,
                Map.of("fullName", "GV Hoa", "phone", "0901000001", "type", "PART_TIME",
                        "subjectIds", List.of(math, physics))).andExpect(status().isOk()));
        teacher = new NewTeacher(created.at("/teacher/id").asText(), created.at("/teacher/username").asText());
        mathClass = createClass("Toán 9A", math, room1, List.of(2, 4, 6));
        physicsClass = createClass("Lý 9B", physics, room2, List.of(3, 5));
    }

    @AfterEach
    void clean() {
        announcementRecipientRepository.deleteAll();
        announcementRepository.deleteAll();
        messageRepository.deleteAll();
        conversationRepository.deleteAll();
        appSettingRepository.deleteAll();
        testScoreRepository.deleteAll();
        classTestRepository.deleteAll();
        homeworkResultRepository.deleteAll();
        homeworkRepository.deleteAll();
        commentRepository.deleteAll();
        processedEventRepository.deleteAll();
        enrollmentHoldRepository.deleteAll();
        notificationRepository.deleteAll();
        attendanceRepository.deleteAll();
        absenceNoticeRepository.deleteAll();
        sessionRepository.deleteAll();
        enrollmentRepository.deleteAll();
        accountStudentRepository.deleteAll();
        registrationRepository.deleteAll();
        classRepository.deleteAll();
        teacherRepository.deleteAll();
        studentRepository.deleteAll();
        subjectRepository.deleteAll();
        levelRepository.deleteAll();
        schoolRepository.deleteAll();
        roomRepository.deleteAll();
        auditLogRepository.deleteAll();
        invalidatedTokenRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Nested
    @DisplayName("The month: who has which sessions")
    class Month {

        @Test
        @DisplayName("Sessions are made for the month; cancelled ones say so, a makeup for the class is there")
        void monthSessions() throws Exception {
            String an = createStudent("Nguyễn An");
            enroll(an, mathClass);
            enroll(an, physicsClass);
            JsonNode month = prepare("2027-01");
            assertThat(month.at("/enrollments")).hasSize(2);
            assertThat(sessions(month, "Toán 9A", "2027-01")).hasSize(13);
            assertThat(sessions(month, "Lý 9B", "2027-01")).hasSize(8);
            assertThat(clazz(month, "Toán 9A").at("/weekdays")).extracting(JsonNode::asInt)
                    .containsExactlyInAnyOrder(2, 4, 6);

            // A missed session stays as it is (it is charged); a cancelled one is marked.
            clock.setInstant(at("2027-01-12", "18:10"));
            send(put("/teacher/sessions/" + sessionOn(physicsClass, "2027-01-12") + "/attendance"),
                    teacherToken(), Map.of("items", List.of(Map.of("studentId", an, "status", "ABSENT_UNNOTIFIED"))))
                    .andExpect(status().isOk());
            clock.setInstant(at("2027-01-19", "09:00"));
            cancel(sessionOn(mathClass, "2027-01-20"));
            send(post("/admin/classes/" + mathClass + "/sessions"), adminToken,
                    Map.of("date", "2027-01-23", "startTime", "09:00", "endTime", "10:30", "wholeClass", true))
                    .andExpect(status().isOk());

            // Asked for February, January comes along: finance-service settles it then.
            clock.setInstant(at("2027-02-01", "08:00"));
            month = prepare("2027-02");
            assertThat(sessions(month, "Toán 9A", "2027-02")).hasSize(12);
            assertThat(sessions(month, "Lý 9B", "2027-01")).hasSize(8)
                    .noneMatch(s -> s.at("/status").asText().equals("CANCELLED"));
            List<JsonNode> january = sessions(month, "Toán 9A", "2027-01");
            assertThat(january).hasSize(14);
            assertThat(january).filteredOn(s -> s.at("/status").asText().equals("CANCELLED")).singleElement()
                    .satisfies(s -> assertThat(s.at("/date").asText()).isEqualTo("2027-01-20"));
            assertThat(january).filteredOn(s -> s.at("/type").asText().equals("MAKEUP")).singleElement()
                    .satisfies(s -> assertThat(s.at("/wholeClass").asBoolean()).isTrue());
        }

        @Test
        @DisplayName("Trial, joining for real, holds, leaving and discounts")
        void monthEnrollments() throws Exception {
            String chi = createStudent("Lê Chi");
            String trial = result(send(post("/admin/enrollments"), adminToken,
                    Map.of("studentId", chi, "classId", mathClass, "trial", true))).at("/id").asText();
            assertThat(prepare("2027-01").at("/enrollments")).isEmpty(); // a trial isn't charged
            clock.setInstant(at("2027-01-15", "10:00"));
            send(post("/admin/enrollments/" + trial + "/activate"), adminToken, null).andExpect(status().isOk());
            assertThat(prepare("2027-01").at("/enrollments/0/billableFrom").asText()).isEqualTo("2027-01-15");

            String an = createStudent("Nguyễn An");
            String mathEnrollment = enroll(an, mathClass);
            send(put("/admin/enrollments/" + mathEnrollment + "/discount"), adminToken,
                    Map.of("discountPercent", 10, "reason", "SCHOLARSHIP")).andExpect(status().isOk());
            String physicsEnrollment = enroll(an, physicsClass);
            clock.setInstant(at("2027-01-16", "09:00"));
            send(post("/admin/enrollments/" + mathEnrollment + "/hold"), adminToken, null).andExpect(status().isOk());
            send(post("/admin/enrollments/" + physicsEnrollment + "/leave"), adminToken, Map.of("date", "2027-01-15"))
                    .andExpect(status().isOk());

            JsonNode february = prepare("2027-02");
            JsonNode onHold = enrollment(february, mathEnrollment);
            assertThat(onHold.at("/status").asText()).isEqualTo("ON_HOLD");
            assertThat(onHold.at("/discountPercent").asInt()).isEqualTo(10);
            assertThat(onHold.at("/holds/0/fromDate").asText()).isEqualTo("2027-01-16");
            assertThat(onHold.at("/holds/0/toDate").asText("null")).isEqualTo("null");
            assertThat(enrollment(february, physicsEnrollment).at("/leftAt").asText()).isEqualTo("2027-01-15");
            // Two months later there is nothing left to settle for who left.
            assertThat(prepare("2027-03").at("/enrollments").findValuesAsText("id")).doesNotContain(physicsEnrollment);
        }

        @Test
        void directoryAndSettings() throws Exception {
            createStudent("Nguyễn An");
            JsonNode directory = internal("/internal/billing/directory");
            assertThat(directory.at("/students/0/code").asText()).isEqualTo("HS00001");
            assertThat(directory.at("/students/0/fullName").asText()).isEqualTo("Nguyễn An");
            assertThat(directory.at("/classes").findValuesAsText("name")).containsExactlyInAnyOrder("Toán 9A", "Lý 9B");
            assertThat(directory.at("/admins").findValuesAsText("name")).containsExactly(ADMIN);
            JsonNode settings = internal("/internal/billing/settings");
            assertThat(settings.at("/invoiceDay").asInt()).isEqualTo(1);
            assertThat(settings.at("/dueDays").asInt()).isEqualTo(10);
            assertThat(settings.at("/reminderDays").asInt()).isEqualTo(3);
        }
    }

    @Nested
    @DisplayName("Audit rows and alerts from finance-service")
    class Events {

        @Test
        @DisplayName("Handled once, however often they come")
        void once() throws Exception {
            String an = createStudent("Nguyễn An");
            String family = familyToken(createFamilyAccount(an, "0912000001"));
            Map<String, Object> audit = Map.of("id", "e1", "audit", Map.of("userId", "u1", "ip", "10.0.0.9",
                    "action", "ISSUE", "tableName", "invoices", "recordId", "i1", "oldValue", "{\"a\":1}",
                    "newValue", "{\"a\":2}", "at", "2026-12-11T01:02:03Z"));
            Map<String, Object> notice = Map.of("id", "e2", "notice", Map.of("studentId", an, "type", "INVOICE_ISSUED",
                    "title", "Học phí", "message", "Phiếu PT00001", "invoiceId", "i1"));
            events(List.of(audit, notice)).andExpect(jsonPath("$.result.applied").value(2));
            events(List.of(audit, notice)).andExpect(jsonPath("$.result.applied").value(0));

            assertThat(auditLogRepository.findAll()).filteredOn(a -> "i1".equals(a.getRecordId())).singleElement()
                    .satisfies(a -> {
                        assertThat(a.getUserId()).isEqualTo("u1");
                        assertThat(a.getIp()).isEqualTo("10.0.0.9");
                        assertThat(a.getAction()).isEqualTo("ISSUE");
                        assertThat(a.getNewValue()).isEqualTo("{\"a\":2}");
                        assertThat(a.getCreatedAt()).isEqualTo(Instant.parse("2026-12-11T01:02:03Z"));
                    });
            JsonNode items = result(send(get("/me/notifications"), family, null)).at("/items");
            assertThat(items).hasSize(1);
            assertThat(items.at("/0/type").asText()).isEqualTo("INVOICE_ISSUED");
            assertThat(items.at("/0/invoiceId").asText()).isEqualTo("i1");
        }

        @Test
        @DisplayName("All of a delivery or none of it")
        void allOrNothing() throws Exception {
            events(List.of(Map.of("id", "e1", "audit", Map.of("action", "ISSUE", "tableName", "invoices", "recordId", "i1",
                    "at", "2026-12-11T01:02:03Z")), Map.of("id", "e2", "audit", Map.of("action", "NO_SUCH_ACTION"))))
                    .andExpect(status().is4xxClientError());
            assertThat(processedEventRepository.count()).isZero();
            assertThat(auditLogRepository.findAll()).noneMatch(a -> "i1".equals(a.getRecordId()));
        }

        @Test
        @DisplayName("Only finance-service, with the key")
        void onlyWithTheKey() throws Exception {
            send(post("/internal/billing/events"), adminToken, Map.of("events", List.of())).andExpect(status().isUnauthorized());
            send(post("/internal/billing/months/2027-01/prepare"), adminToken, null).andExpect(status().isUnauthorized());
            // The fee screens are finance-service's now.
            send(get("/admin/invoices"), adminToken, null).andExpect(status().isNotFound());
        }

        private ResultActions events(List<Map<String, Object>> events) throws Exception {
            return mockMvc.perform(post("/internal/billing/events").header("X-Service-Key", SERVICE_KEY)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(Map.of("events", events))));
        }
    }

    // ----- helpers -----

    /** Called by finance-service, with the shared key. */
    private JsonNode internal(String url) throws Exception {
        return result(mockMvc.perform(get(url).header("X-Service-Key", SERVICE_KEY))
                .andExpect(status().isOk()));
    }

    record NewTeacher(String id, String username) {
    }

    private static Instant at(String date, String time) {
        return LocalDateTime.of(LocalDate.parse(date), LocalTime.parse(time)).atZone(VN).toInstant();
    }

    private JsonNode prepare(String month) throws Exception {
        return result(mockMvc.perform(post("/internal/billing/months/" + month + "/prepare")
                .header("X-Service-Key", SERVICE_KEY)).andExpect(status().isOk()));
    }

    private static JsonNode clazz(JsonNode month, String name) {
        return StreamSupport.stream(month.at("/classes").spliterator(), false)
                .filter(c -> c.at("/name").asText().equals(name)).findFirst().orElseThrow();
    }

    private static List<JsonNode> sessions(JsonNode month, String className, String period) {
        return StreamSupport.stream(clazz(month, className).at("/sessions").spliterator(), false)
                .filter(s -> s.at("/date").asText().startsWith(period)).toList();
    }

    private static JsonNode enrollment(JsonNode month, String id) {
        return StreamSupport.stream(month.at("/enrollments").spliterator(), false)
                .filter(e -> e.at("/id").asText().equals(id)).findFirst().orElseThrow();
    }

    private void cancel(String sessionId) throws Exception {
        send(post("/admin/sessions/" + sessionId + "/cancel"), adminToken, Map.of("reason", "Nghỉ"))
                .andExpect(status().isOk());
    }

    private String sessionOn(String classId, String date) throws Exception {
        send(post("/admin/sessions/generate"), adminToken, Map.of("from", date, "to", date, "classId", classId));
        JsonNode list = result(send(get("/admin/sessions").param("from", date).param("to", date)
                .param("classId", classId), adminToken, null));
        assertThat(list).as("session of %s on %s", classId, date).hasSize(1);
        return list.at("/0/id").asText();
    }

    private String createClass(String name, String subject, String room, List<Integer> weekdays) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("name", name);
        body.put("subjectId", subject);
        body.put("levelId", grade9);
        body.put("teacherId", teacher.id);
        body.put("roomId", room);
        body.put("startDate", START);
        body.put("endDate", END);
        body.put("maxStudents", 20);
        body.put("schedules", weekdays.stream()
                .map(day -> Map.<String, Object>of("weekday", day, "startTime", "18:00", "endTime", "19:30")).toList());
        return id(send(post("/admin/classes"), adminToken, body));
    }

    private String createStudent(String name) throws Exception {
        return id(send(post("/admin/students"), adminToken,
                Map.of("fullName", name, "schoolId", leLoiSchool, "schoolGrade", "9")));
    }

    private String enroll(String student, String clazz) throws Exception {
        return result(send(post("/admin/enrollments"), adminToken, Map.of("studentId", student, "classId", clazz))
                .andExpect(status().isOk())).at("/id").asText();
    }

    private String createFamilyAccount(String student, String username) throws Exception {
        return result(send(post("/admin/students/" + student + "/accounts/new"), adminToken,
                Map.of("username", username)).andExpect(status().isOk())).at("/user/username").asText();
    }

    private String teacherToken() throws Exception {
        return knownPasswordToken(teacher.username);
    }

    private String familyToken(String username) throws Exception {
        return knownPasswordToken(username);
    }

    private String knownPasswordToken(String username) throws Exception {
        User user = userRepository.findByUsername(username).orElseThrow();
        user.setPasswordHash(passwordEncoder.encode(PASSWORD));
        user.setMustChangePassword(false);
        userRepository.save(user);
        return loginToken(username, PASSWORD);
    }

    private String id(ResultActions actions) throws Exception {
        return result(actions.andExpect(status().isOk())).at("/id").asText();
    }

    private String loginToken(String username, String password) throws Exception {
        return result(send(post("/auth/login"), null, Map.of("username", username, "password", password))
                .andExpect(status().isOk())).at("/token").asText();
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String token, Object body) throws Exception {
        // Classes are opened from teaching registrations: an old-style class body becomes a registration + new body.
        body = TestRegistrations.classBody(body,
                new TestRegistrations.Repos(registrationRepository, teacherRepository, subjectRepository, levelRepository));
        if (token != null) {
            request.header(AUTHORIZATION, "Bearer " + token);
        }
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body));
        }
        return mockMvc.perform(request);
    }

    private JsonNode result(ResultActions actions) throws Exception {
        return objectMapper.readTree(actions.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8))
                .get("result");
    }
}
