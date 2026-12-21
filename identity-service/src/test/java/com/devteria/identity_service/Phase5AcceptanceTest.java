package com.devteria.identity_service;

import com.devteria.identity_service.entity.AuditLog;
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
 * Acceptance criteria of docs/spec/phase-5-hoc-tap.md, end to end on H2. "Toán 9A" (Mon-Wed-Fri 18:00, from Monday
 * 14/12/2026) is taught by GV Hoa; "Lý 9B" (Tue-Thu) by GV Nam. An and Bình are in Toán 9A, each with a family
 * account.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(Phase1AcceptanceTest.ClockConfig.class)
@DisplayName("Phase 5 acceptance criteria")
class Phase5AcceptanceTest {

    static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");
    static final String ADMIN = "admin.p5";
    static final String PASSWORD = "Password123";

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
    @Autowired PaymentRepository paymentRepository;
    @Autowired InvoiceRepository invoiceRepository;
    @Autowired FeePlanRepository feePlanRepository;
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
    NewTeacher hoa;
    NewTeacher nam;
    String mathClass;
    String physicsClass;
    String an;
    String binh;
    String anFamily;
    String binhFamily;
    String hoaToken;
    String namToken;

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
        String math = id(send(post("/admin/subjects"), adminToken, Map.of("name", "Toán")));
        String physics = id(send(post("/admin/subjects"), adminToken, Map.of("name", "Vật lý")));
        String grade9 = id(send(post("/admin/levels"), adminToken, Map.of("name", "Lớp 9")));
        leLoiSchool = id(send(post("/admin/schools"), adminToken, Map.of("name", "THCS Lê Lợi")));
        String room1 = id(send(post("/admin/rooms"), adminToken, Map.of("name", "P101", "capacity", 20)));
        String room2 = id(send(post("/admin/rooms"), adminToken, Map.of("name", "P102", "capacity", 20)));
        hoa = createTeacher("GV Hoa", "0901000001", List.of(math, physics));
        nam = createTeacher("GV Nam", "0901000002", List.of(math, physics));
        mathClass = createClass("Toán 9A", math, grade9, hoa.id, room1, List.of(2, 4, 6));
        physicsClass = createClass("Lý 9B", physics, grade9, nam.id, room2, List.of(3, 5));
        an = createStudent("Nguyễn An");
        binh = createStudent("Trần Bình");
        enroll(an, mathClass);
        enroll(binh, mathClass);
        anFamily = knownPasswordToken(createFamilyAccount(an, "0912000001"));
        binhFamily = knownPasswordToken(createFamilyAccount(binh, "0912000002"));
        hoaToken = knownPasswordToken(hoa.username);
        namToken = knownPasswordToken(nam.username);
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
        paymentRepository.deleteAll();
        invoiceRepository.deleteAll();
        feePlanRepository.deleteAll();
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

    // ---------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("1. Draft scores don't reach the family; published ones do")
    class DraftScores {

        @Test
        void hiddenUntilPublished() throws Exception {
            String test = createTest(hoaToken, mathClass, "Kiểm tra 15 phút", "2026-12-14", null);
            // One decimal at most, between 0 and the max score.
            send(put("/teacher/tests/" + test + "/scores"), hoaToken, scores(an, 10.5))
                    .andExpect(jsonPath("$.code").value(1078));
            send(put("/teacher/tests/" + test + "/scores"), hoaToken, scores(an, 7.25))
                    .andExpect(jsonPath("$.code").value(1078));
            send(put("/teacher/tests/" + test + "/scores"), hoaToken, Map.of("items", List.of(
                    Map.of("studentId", an, "score", 8.5), Map.of("studentId", binh, "score", 4))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.result.test.published").value(false));

            assertThat(result(send(get("/family/students/" + an + "/scores"), anFamily, null))).isEmpty();
            assertThat(notifications(anFamily)).isEmpty();
            // The Admin sees drafts, marked as such.
            send(get("/admin/students/" + an + "/scores"), adminToken, null)
                    .andExpect(jsonPath("$.result[0].published").value(false));

            send(post("/teacher/tests/" + test + "/publish"), hoaToken, null)
                    .andExpect(jsonPath("$.result.test.published").value(true));
            JsonNode mine = result(send(get("/family/students/" + an + "/scores"), anFamily, null));
            assertThat(mine).hasSize(1);
            assertThat(mine.at("/0/score").decimalValue()).isEqualByComparingTo("8.5");
            assertThat(mine.at("/0/maxScore").decimalValue()).isEqualByComparingTo("10");
            assertThat(mine.at("/0/testName").asText()).isEqualTo("Kiểm tra 15 phút");
            // Families are told; a score below 50% of the max is an alert (PH-11).
            assertThat(types(anFamily)).containsExactly("TEST_PUBLISHED");
            assertThat(types(binhFamily)).containsExactly("LOW_SCORE");
            assertThat(notifications(binhFamily).get(0).at("/message").asText()).contains("4,0/10");
            // A published test isn't deleted.
            send(delete("/teacher/tests/" + test), hoaToken, null).andExpect(jsonPath("$.code").value(1081));
        }
    }

    // ---------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("2. Student A's family can't read student B's scores or comments")
    class FamilyScope {

        @Test
        void otherChildForbidden() throws Exception {
            String test = createTest(hoaToken, mathClass, "Giữa kỳ", "2026-12-14", 20);
            send(put("/teacher/tests/" + test + "/scores"), hoaToken, Map.of("items", List.of(
                    Map.of("studentId", an, "score", 17), Map.of("studentId", binh, "score", 15.5))));
            send(post("/teacher/tests/" + test + "/publish"), hoaToken, null).andExpect(status().isOk());
            clock.setInstant(at("2026-12-14", "19:00"));
            String monday = sessionOn(mathClass, "2026-12-14");
            send(put("/teacher/sessions/" + monday + "/comments"), hoaToken, Map.of("items", List.of(
                    Map.of("studentId", an, "content", "Tập trung tốt"),
                    Map.of("studentId", binh, "content", "Cần làm bài tập đầy đủ"))))
                    .andExpect(status().isOk());

            // Own child: only An's score and comment.
            JsonNode scores = result(send(get("/family/students/" + an + "/scores"), anFamily, null));
            assertThat(scores).hasSize(1);
            assertThat(scores.at("/0/score").decimalValue()).isEqualByComparingTo("17");
            JsonNode comments = result(send(get("/family/students/" + an + "/comments"), anFamily, null));
            assertThat(comments).hasSize(1);
            assertThat(comments.at("/0/content").asText()).isEqualTo("Tập trung tốt");
            assertThat(comments.at("/0/teacherName").asText()).isEqualTo("GV Hoa");
            JsonNode journal = result(send(get("/family/students/" + an + "/journal").param("month", "2026-12"),
                    anFamily, null));
            assertThat(journal).hasSize(1);
            assertThat(journal.at("/0/comment").asText()).isEqualTo("Tập trung tốt");

            // Someone else's child: 403 everywhere.
            for (String path : List.of("/scores", "/comments", "/homework", "/journal?month=2026-12")) {
                send(get("/family/students/" + binh + path), anFamily, null).andExpect(status().isForbidden());
            }
            // Teachers and families can't use the Admin's read-only screens.
            send(get("/admin/students/" + an + "/scores"), hoaToken, null).andExpect(status().isForbidden());
            send(get("/admin/students/" + an + "/comments"), anFamily, null).andExpect(status().isForbidden());
        }

        @Test
        void leftStudentKeepsHistory() throws Exception {
            String test = createTest(hoaToken, mathClass, "Kiểm tra chương 1", "2026-12-14", null);
            send(put("/teacher/tests/" + test + "/scores"), hoaToken, scores(an, 9));
            send(post("/teacher/tests/" + test + "/publish"), hoaToken, null);
            send(put("/teacher/classes/" + mathClass + "/monthly-comments").param("month", "2026-12"), hoaToken,
                    Map.of("items", List.of(Map.of("studentId", an, "content", "Tháng này tiến bộ rõ"))))
                    .andExpect(status().isOk());

            String enrollment = result(send(get("/admin/students/" + an + "/enrollments"), adminToken, null)).at("/0/id").asText();
            clock.setInstant(at("2026-12-20", "10:00"));
            send(post("/admin/enrollments/" + enrollment + "/leave"), adminToken, Map.of("date", "2026-12-20"))
                    .andExpect(status().isOk());

            assertThat(result(send(get("/family/students/" + an + "/scores"), anFamily, null))).hasSize(1);
            JsonNode comments = result(send(get("/family/students/" + an + "/comments"), anFamily, null));
            assertThat(comments).hasSize(1);
            assertThat(comments.at("/0/type").asText()).isEqualTo("MONTHLY");
            assertThat(comments.at("/0/period").asText()).isEqualTo("2026-12");
            // The teacher still sees An on that test's sheet.
            JsonNode sheet = result(send(get("/teacher/tests/" + test), hoaToken, null));
            assertThat(StreamSupport.stream(sheet.at("/items").spliterator(), false)
                    .anyMatch(r -> r.at("/studentId").asText().equals(an))).isTrue();
        }
    }

    // ---------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("3. A teacher can't create homework or tests for a class they don't teach")
    class TeacherScope {

        @Test
        void otherClassForbidden() throws Exception {
            send(post("/teacher/classes/" + mathClass + "/homework"), namToken, homework("Bài 1", "2026-12-16", null))
                    .andExpect(status().isForbidden());
            send(post("/teacher/classes/" + mathClass + "/tests"), namToken,
                    Map.of("name", "Kiểm tra", "date", "2026-12-14")).andExpect(status().isForbidden());
            send(put("/teacher/classes/" + mathClass + "/monthly-comments").param("month", "2026-12"), namToken,
                    Map.of("items", List.of(Map.of("studentId", an, "content", "x")))).andExpect(status().isForbidden());
            send(get("/teacher/classes/" + mathClass + "/tests"), namToken, null).andExpect(status().isForbidden());
            send(get("/teacher/classes/" + mathClass + "/stats").param("month", "2026-12"), namToken, null)
                    .andExpect(status().isForbidden());

            // The class's own teacher can; then another teacher can't touch it.
            String test = createTest(hoaToken, mathClass, "Kiểm tra", "2026-12-14", null);
            String hw = id(send(post("/teacher/classes/" + mathClass + "/homework"), hoaToken,
                    homework("Bài 1", "2026-12-16", "https://drive.example.com/bai1")));
            send(put("/teacher/tests/" + test + "/scores"), namToken, scores(an, 5)).andExpect(status().isForbidden());
            send(post("/teacher/tests/" + test + "/publish"), namToken, null).andExpect(status().isForbidden());
            send(put("/teacher/homework/" + hw + "/results"), namToken,
                    Map.of("items", List.of(Map.of("studentId", an, "status", "DONE")))).andExpect(status().isForbidden());
            // A family or the Admin can't write either: the Admin only reads.
            send(post("/teacher/classes/" + mathClass + "/tests"), adminToken,
                    Map.of("name", "x", "date", "2026-12-14")).andExpect(status().isForbidden());
            send(get("/admin/classes/" + mathClass + "/tests"), adminToken, null)
                    .andExpect(jsonPath("$.result[0].name").value("Kiểm tra"));
            send(get("/admin/homework/" + hw), adminToken, null)
                    .andExpect(jsonPath("$.result.canEdit").value(false));
        }

        @Test
        void substituteCommentsOnTheirSessionOnly() throws Exception {
            String monday = sessionOn(mathClass, "2026-12-14");
            send(post("/admin/sessions/" + monday + "/substitute"), adminToken, Map.of("teacherId", nam.id))
                    .andExpect(status().isOk());
            Map<String, Object> body = Map.of("items", List.of(Map.of("studentId", an, "content", "Hiểu bài nhanh")));
            // Not before the session starts.
            send(put("/teacher/sessions/" + monday + "/comments"), namToken, body).andExpect(jsonPath("$.code").value(1053));
            clock.setInstant(at("2026-12-14", "19:30"));
            send(put("/teacher/sessions/" + monday + "/comments"), hoaToken, body).andExpect(status().isForbidden());
            send(put("/teacher/sessions/" + monday + "/comments"), namToken, body)
                    .andExpect(jsonPath("$.result.items[0].content").value("Hiểu bài nhanh"))
                    .andExpect(jsonPath("$.result.templates[0]").value("Tập trung tốt"));
            // The class's teacher still reads it; the substitute can't comment on other sessions of the class.
            send(get("/teacher/sessions/" + monday + "/comments"), hoaToken, null)
                    .andExpect(jsonPath("$.result.canEdit").value(false));
            clock.setInstant(at("2026-12-16", "19:30"));
            send(put("/teacher/sessions/" + sessionOn(mathClass, "2026-12-16") + "/comments"), namToken, body)
                    .andExpect(status().isForbidden());
        }
    }

    // ---------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("4. Changing a published score is audited and the family is told")
    class PublishedEdits {

        @Test
        void auditAndNotify() throws Exception {
            String test = createTest(hoaToken, mathClass, "Kiểm tra 1 tiết", "2026-12-14", null);
            send(put("/teacher/tests/" + test + "/scores"), hoaToken, scores(an, 8.5));
            send(post("/teacher/tests/" + test + "/publish"), hoaToken, null);
            notificationRepository.deleteAll();

            send(put("/teacher/tests/" + test + "/scores"), hoaToken, scores(an, 9)).andExpect(status().isOk());
            AuditLog row = auditLogRepository.findAll().stream()
                    .filter(a -> "test_scores".equals(a.getTableName()) && "UPDATE".equals(String.valueOf(a.getAction())))
                    .findFirst().orElseThrow();
            assertThat(row.getOldValue()).contains("8.5").contains("\"published\":true");
            assertThat(row.getNewValue()).contains("9.0");
            assertThat(row.getUserId()).isEqualTo(userRepository.findByUsername(hoa.username).orElseThrow().getId());
            List<JsonNode> told = notifications(anFamily);
            assertThat(told).hasSize(1);
            assertThat(told.get(0).at("/type").asText()).isEqualTo("SCORE_CHANGED");
            assertThat(told.get(0).at("/message").asText()).contains("8,5/10 → 9,0/10");
            assertThat(notifications(binhFamily)).isEmpty();
            assertThat(result(send(get("/family/students/" + an + "/scores"), anFamily, null)).at("/0/score").decimalValue())
                    .isEqualByComparingTo("9");

            // Dropping below the threshold also alerts; a score added after publishing is a change too.
            send(put("/teacher/tests/" + test + "/scores"), hoaToken, Map.of("items", List.of(
                    Map.of("studentId", an, "score", 3), Map.of("studentId", binh, "score", 6))));
            assertThat(types(anFamily)).contains("LOW_SCORE");
            assertThat(types(binhFamily)).containsExactly("SCORE_CHANGED");
            // Nothing changed, nothing sent.
            int before = notifications(anFamily).size();
            send(put("/teacher/tests/" + test + "/scores"), hoaToken, scores(an, 3));
            assertThat(notifications(anFamily)).hasSize(before);
        }

        @Test
        void draftEditsDoNotNotify() throws Exception {
            String test = createTest(hoaToken, mathClass, "Nháp", "2026-12-14", null);
            send(put("/teacher/tests/" + test + "/scores"), hoaToken, scores(an, 5));
            send(put("/teacher/tests/" + test + "/scores"), hoaToken, scores(an, 6));
            assertThat(notifications(anFamily)).isEmpty();
        }
    }

    // ---------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("5. The progress chart lists scores in date order")
    class ChartOrder {

        @Test
        void oldestFirstWhateverTheEntryOrder() throws Exception {
            // Entered out of order on purpose.
            String third = createTest(hoaToken, mathClass, "Bài 3", "2026-12-21", null);
            String first = createTest(hoaToken, mathClass, "Bài 1", "2026-12-14", null);
            String second = createTest(hoaToken, mathClass, "Bài 2", "2026-12-16", 20);
            send(put("/teacher/tests/" + third + "/scores"), hoaToken, scores(an, 9));
            send(put("/teacher/tests/" + first + "/scores"), hoaToken, scores(an, 6));
            send(put("/teacher/tests/" + second + "/scores"), hoaToken, scores(an, 15));
            for (String t : List.of(second, third, first)) {
                send(post("/teacher/tests/" + t + "/publish"), hoaToken, null).andExpect(status().isOk());
            }
            // A test of another class the student isn't in never shows up.
            String other = createTest(namToken, physicsClass, "Lý", "2026-12-15", null);
            send(post("/teacher/tests/" + other + "/publish"), namToken, null);

            JsonNode scores = result(send(get("/family/students/" + an + "/scores"), anFamily, null));
            assertThat(StreamSupport.stream(scores.spliterator(), false).map(s -> s.at("/testName").asText()))
                    .containsExactly("Bài 1", "Bài 2", "Bài 3");
            assertThat(StreamSupport.stream(scores.spliterator(), false).map(s -> s.at("/date").asText()))
                    .containsExactly("2026-12-14", "2026-12-16", "2026-12-21");

            // The teacher's statistics line scores up with the tests in the same order.
            JsonNode stats = result(send(get("/teacher/classes/" + mathClass + "/stats").param("month", "2026-12"),
                    hoaToken, null));
            assertThat(StreamSupport.stream(stats.at("/tests").spliterator(), false).map(t -> t.at("/name").asText()))
                    .containsExactly("Bài 1", "Bài 2", "Bài 3");
            JsonNode anRow = StreamSupport.stream(stats.at("/students").spliterator(), false)
                    .filter(r -> r.at("/studentId").asText().equals(an)).findFirst().orElseThrow();
            assertThat(anRow.at("/scores/0").decimalValue()).isEqualByComparingTo("6");
            assertThat(anRow.at("/scores/2").decimalValue()).isEqualByComparingTo("9");
        }
    }

    // ---------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("GV-07 / GV-11: homework marks, overdue alerts and teacher statistics")
    class HomeworkAndStats {

        @Test
        void homeworkMarkingAndAlert() throws Exception {
            send(post("/teacher/classes/" + mathClass + "/homework"), hoaToken, homework("Bài 1", "2026-12-16", "ftp://x"))
                    .andExpect(jsonPath("$.code").value(1085));
            send(post("/teacher/classes/" + mathClass + "/homework"), hoaToken, homework("Bài 1", "2026-12-10", null))
                    .andExpect(jsonPath("$.code").value(1036));
            String hw = id(send(post("/teacher/classes/" + mathClass + "/homework"), hoaToken,
                    homework("Bài tập chương 1", "2026-12-16", "https://drive.example.com/c1")));

            // Before the due date, "not done" sends nothing.
            send(put("/teacher/homework/" + hw + "/results"), hoaToken, Map.of("items", List.of(
                    Map.of("studentId", an, "status", "NOT_DONE")))).andExpect(status().isOk());
            assertThat(notifications(anFamily)).isEmpty();
            send(delete("/teacher/homework/" + hw), hoaToken, null).andExpect(jsonPath("$.code").value(1082));

            // On the due date: Bình is done with a score, An still isn't → one alert to An's family.
            clock.setInstant(at("2026-12-16", "19:30"));
            Map<String, Object> marks = Map.of("items", List.of(
                    Map.of("studentId", an, "status", "NOT_DONE", "comment", "Chưa làm câu 3"),
                    Map.of("studentId", binh, "status", "DONE", "score", 9.5)));
            send(put("/teacher/homework/" + hw + "/results"), hoaToken, marks)
                    .andExpect(jsonPath("$.result.homework.markedCount").value(2));
            send(put("/teacher/homework/" + hw + "/results"), hoaToken, marks);
            assertThat(types(anFamily)).containsExactly("HOMEWORK_MISSED");
            assertThat(notifications(binhFamily)).isEmpty();

            clock.setInstant(at("2026-12-17", "08:00"));
            JsonNode mine = result(send(get("/family/students/" + an + "/homework"), anFamily, null));
            assertThat(mine).hasSize(1);
            assertThat(mine.at("/0/status").asText()).isEqualTo("NOT_DONE");
            assertThat(mine.at("/0/overdue").asBoolean()).isTrue();
            assertThat(mine.at("/0/homework/attachment").asText()).isEqualTo("https://drive.example.com/c1");
            JsonNode binhs = result(send(get("/family/students/" + binh + "/homework"), binhFamily, null));
            assertThat(binhs.at("/0/score").decimalValue()).isEqualByComparingTo("9.5");
            assertThat(binhs.at("/0/overdue").asBoolean()).isFalse();
        }

        @Test
        void absentOftenAndSessionsTaught() throws Exception {
            for (String day : List.of("2026-12-14", "2026-12-16", "2026-12-18")) {
                String session = sessionOn(mathClass, day);
                clock.setInstant(at(day, "19:00"));
                send(put("/teacher/sessions/" + session + "/attendance"), hoaToken, Map.of("items", List.of(
                        Map.of("studentId", an, "status", "ABSENT_UNNOTIFIED"),
                        Map.of("studentId", binh, "status", "PRESENT")))).andExpect(status().isOk());
                send(post("/teacher/sessions/" + session + "/close"), hoaToken, Map.of("content", "Chương 1"))
                        .andExpect(status().isOk());
            }
            JsonNode stats = result(send(get("/teacher/classes/" + mathClass + "/stats").param("month", "2026-12"),
                    hoaToken, null));
            assertThat(stats.at("/sessionsTaught").asLong()).isEqualTo(3);
            assertThat(stats.at("/frequentAbsences").asInt()).isEqualTo(3);
            Map<String, JsonNode> rows = new HashMap<>();
            stats.at("/students").forEach(r -> rows.put(r.at("/studentId").asText(), r));
            assertThat(rows.get(an).at("/absences").asInt()).isEqualTo(3);
            assertThat(rows.get(an).at("/absentOften").asBoolean()).isTrue();
            assertThat(rows.get(binh).at("/absentOften").asBoolean()).isFalse();
        }
    }

    // ----- helpers -----

    record NewTeacher(String id, String username) {
    }

    private static Instant at(String date, String time) {
        return LocalDateTime.of(LocalDate.parse(date), LocalTime.parse(time)).atZone(VN).toInstant();
    }

    private static Map<String, Object> scores(String studentId, double score) {
        return Map.of("items", List.of(Map.of("studentId", studentId, "score", score)));
    }

    private static Map<String, Object> homework(String title, String due, String link) {
        Map<String, Object> body = new HashMap<>();
        body.put("title", title);
        body.put("description", "Làm bài 1 đến 5");
        body.put("dueDate", due);
        body.put("attachment", link);
        return body;
    }

    private String createTest(String token, String classId, String name, String date, Integer max) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("name", name);
        body.put("date", date);
        if (max != null) {
            body.put("maxScore", max);
        }
        return id(send(post("/teacher/classes/" + classId + "/tests"), token, body));
    }

    private List<JsonNode> notifications(String token) throws Exception {
        List<JsonNode> list = new ArrayList<>();
        result(send(get("/me/notifications"), token, null)).at("/items").forEach(list::add);
        return list;
    }

    private List<String> types(String token) throws Exception {
        return notifications(token).stream().map(n -> n.at("/type").asText()).toList();
    }

    private String sessionOn(String classId, String date) throws Exception {
        JsonNode list = result(send(get("/admin/sessions").param("from", date).param("to", date)
                .param("classId", classId), adminToken, null));
        assertThat(list).as("session of %s on %s", classId, date).hasSize(1);
        return list.at("/0/id").asText();
    }

    private NewTeacher createTeacher(String name, String phone, List<String> subjects) throws Exception {
        JsonNode created = result(send(post("/admin/teachers"), adminToken,
                Map.of("fullName", name, "phone", phone, "type", "PART_TIME", "subjectIds", subjects))
                .andExpect(status().isOk()));
        return new NewTeacher(created.at("/teacher/id").asText(), created.at("/teacher/username").asText());
    }

    private String createClass(String name, String subject, String level, String teacher, String room,
                               List<Integer> weekdays) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("name", name);
        body.put("subjectId", subject);
        body.put("levelId", level);
        body.put("teacherId", teacher);
        body.put("roomId", room);
        body.put("startDate", "2026-12-14");
        body.put("endDate", "2027-05-31");
        body.put("maxStudents", 20);
        body.put("schedules", weekdays.stream()
                .map(day -> Map.<String, Object>of("weekday", day, "startTime", "18:00", "endTime", "19:30")).toList());
        return id(send(post("/admin/classes"), adminToken, body));
    }

    private String createStudent(String name) throws Exception {
        return id(send(post("/admin/students"), adminToken,
                Map.of("fullName", name, "schoolId", leLoiSchool, "schoolGrade", "9")));
    }

    private void enroll(String student, String clazz) throws Exception {
        send(post("/admin/enrollments"), adminToken, Map.of("studentId", student, "classId", clazz))
                .andExpect(status().isOk());
    }

    private String createFamilyAccount(String student, String username) throws Exception {
        return result(send(post("/admin/students/" + student + "/accounts/new"), adminToken,
                Map.of("username", username)).andExpect(status().isOk())).at("/user/username").asText();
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
