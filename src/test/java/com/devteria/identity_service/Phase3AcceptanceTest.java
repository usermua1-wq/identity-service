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
import java.time.ZoneId;
import java.util.*;
import java.util.stream.StreamSupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Acceptance criteria of spec/phase-3-buoi-hoc.md, end to end through the security filter chain, services and H2.
 * Shares Phase1AcceptanceTest's clock: "today" is Saturday 2026-12-12, 09:00 in Vietnam. The main class meets
 * Mon-Wed-Fri 18:00-19:30 from Monday 2026-12-14, so creating it generates the next 4 weeks of sessions.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(Phase1AcceptanceTest.ClockConfig.class)
@DisplayName("Phase 3 acceptance criteria")
class Phase3AcceptanceTest {

    static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");
    static final String ADMIN = "admin.p3";
    static final String PASSWORD = "Password123";
    static final String START = "2026-12-14"; // a Monday
    static final String END = "2027-03-31";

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
    @Autowired TeacherRepository teacherRepository;
    @Autowired StudentRepository studentRepository;
    @Autowired SubjectRepository subjectRepository;
    @Autowired LevelRepository levelRepository;
    @Autowired SchoolRepository schoolRepository;
    String leLoiSchool;
    @Autowired RoomRepository roomRepository;

    String adminToken;
    String math;
    String grade9;
    String room1;
    String room2;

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
        grade9 = id(send(post("/admin/levels"), adminToken, Map.of("name", "Lớp 9")));
        leLoiSchool = id(send(post("/admin/schools"), adminToken, Map.of("name", "THCS Lê Lợi")));
        room1 = id(send(post("/admin/rooms"), adminToken, Map.of("name", "P101", "capacity", 20)));
        room2 = id(send(post("/admin/rooms"), adminToken, Map.of("name", "P102", "capacity", 20)));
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
    @DisplayName("1. Generating sessions for a Mon-Wed-Fri class creates the right sessions for the range, and no duplicates when run again")
    class Generation {

        @Test
        void creatingAClassGeneratesTheNextWeeks() throws Exception {
            String teacher = createTeacher("0901000001").id;
            String clazz = createClass("Toán 9A", teacher, room1, 20, List.of(2, 4, 6), "18:00", "19:30", START, END);
            JsonNode sessions = sessions(clazz, "2026-12-01", "2027-03-31");
            // 4 weeks from Saturday 12-12 is up to Friday 2027-01-08: 12 Mon/Wed/Fri sessions.
            assertThat(dates(sessions)).containsExactly("2026-12-14", "2026-12-16", "2026-12-18", "2026-12-21",
                    "2026-12-23", "2026-12-25", "2026-12-28", "2026-12-30", "2027-01-01", "2027-01-04", "2027-01-06",
                    "2027-01-08");
            for (JsonNode s : sessions) {
                assertThat(s.at("/startTime").asText()).startsWith("18:00");
                assertThat(s.at("/endTime").asText()).startsWith("19:30");
                assertThat(s.at("/status").asText()).isEqualTo("SCHEDULED");
                assertThat(s.at("/roomName").asText()).isEqualTo("P101");
            }
        }

        @Test
        void generateForARangeThenAgainCreatesNothing() throws Exception {
            String teacher = createTeacher("0901000001").id;
            // Starts beyond the 4 generated weeks, so it has no sessions yet.
            String clazz = createClass("Toán 9B", teacher, room1, 20, List.of(2, 4, 6), "18:00", "19:30",
                    "2027-03-01", "2027-03-31");
            assertThat(sessions(clazz, "2027-03-01", "2027-03-31")).isEmpty();

            send(post("/admin/sessions/generate"), adminToken, Map.of("from", "2027-03-01", "to", "2027-03-14"))
                    .andExpect(jsonPath("$.result.created").value(6));
            assertThat(dates(sessions(clazz, "2027-03-01", "2027-03-31"))).containsExactly(
                    "2027-03-01", "2027-03-03", "2027-03-05", "2027-03-08", "2027-03-10", "2027-03-12");

            // Running it again, even after moving a session, creates nothing.
            String first = sessions(clazz, "2027-03-01", "2027-03-01").at("/0/id").asText();
            send(post("/admin/sessions/" + first + "/reschedule"), adminToken,
                    Map.of("date", "2027-03-02", "startTime", "18:00", "endTime", "19:30"))
                    .andExpect(status().isOk());
            send(post("/admin/sessions/generate"), adminToken, Map.of("from", "2027-03-01", "to", "2027-03-14"))
                    .andExpect(jsonPath("$.result.created").value(0));

            // A wider range adds only the missing ones, and stops at the class's end date.
            send(post("/admin/sessions/generate"), adminToken, Map.of("from", "2027-03-01", "to", "2027-04-30"))
                    .andExpect(jsonPath("$.result.created").value(8));
            assertThat(sessions(clazz, "2027-03-01", "2027-04-30")).hasSize(14);
        }

        @Test
        void movedOrSubstitutedSessionsRespectBr04() throws Exception {
            String teacherA = createTeacher("0901000001").id;
            String teacherB = createTeacher("0901000002").id;
            String classA = createClass("Toán 9A", teacherA, room1, 20, List.of(2, 4, 6), "18:00", "19:30", START, END);
            createClass("Toán 9C", teacherB, room2, 20, List.of(3), "18:00", "19:30", START, END);
            String monday = sessionOn(classA, "2026-12-14");
            // Moving A's Monday to Tuesday 18:00 in P102: the room is taken by 9C then.
            send(post("/admin/sessions/" + monday + "/reschedule"), adminToken,
                    Map.of("date", "2026-12-15", "startTime", "18:00", "endTime", "19:30", "roomId", room2))
                    .andExpect(jsonPath("$.code").value(1031));
            // Teacher B can't substitute on Tuesday 18:00, but can on Monday.
            send(post("/admin/sessions/" + monday + "/reschedule"), adminToken,
                    Map.of("date", "2026-12-15", "startTime", "18:00", "endTime", "19:30"))
                    .andExpect(status().isOk());
            send(post("/admin/sessions/" + monday + "/substitute"), adminToken, Map.of("teacherId", teacherB))
                    .andExpect(jsonPath("$.code").value(1030));
            send(post("/admin/sessions/" + sessionOn(classA, "2026-12-16") + "/substitute"), adminToken,
                    Map.of("teacherId", teacherB))
                    .andExpect(jsonPath("$.result.substitute").value(true));
        }
    }

    // ---------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("2. An absence reported after the start is refused; a valid one is pre-filled in attendance")
    class Absences {

        @Test
        void lateNoticeRefusedValidNoticePrefilled() throws Exception {
            NewTeacher teacher = createTeacher("0901000001");
            String clazz = createClass("Toán 9A", teacher.id, room1, 20, List.of(2, 4, 6), "18:00", "19:30", START, END);
            String an = createStudent("Nguyễn An");
            String binh = createStudent("Trần Bình");
            enroll(an, clazz);
            enroll(binh, clazz);
            String family = familyToken(createFamilyAccount(an, "0912000001"));
            String monday = sessionOn(clazz, "2026-12-14");
            String wednesday = sessionOn(clazz, "2026-12-16");

            // Before the start: accepted, for two sessions at once.
            JsonNode notices = result(send(post("/family/students/" + an + "/absences"), family,
                    Map.of("sessionIds", List.of(monday, wednesday), "reason", "Ốm"))
                    .andExpect(status().isOk()));
            assertThat(notices).hasSize(2);
            send(post("/family/students/" + an + "/absences"), family, Map.of("sessionIds", List.of(monday)))
                    .andExpect(jsonPath("$.code").value(1057));
            // Another family's child is out of reach.
            send(post("/family/students/" + binh + "/absences"), family, Map.of("sessionIds", List.of(monday)))
                    .andExpect(status().isForbidden());

            // Wednesday 18:05: too late to report Wednesday or to withdraw its notice.
            clock.setInstant(at("2026-12-16", "18:05"));
            send(post("/family/students/" + binh + "/absences"), familyToken(createFamilyAccount(binh, "0912000002")),
                    Map.of("sessionIds", List.of(wednesday)))
                    .andExpect(jsonPath("$.code").value(1056));
            String wednesdayNotice = notices.at("/1/id").asText();
            send(post("/family/absences/" + wednesdayNotice + "/cancel"), family, null)
                    .andExpect(jsonPath("$.code").value(1056));

            // The teacher's attendance list shows An as notified absent, before anything is saved.
            JsonNode detail = result(send(get("/teacher/sessions/" + wednesday), teacherToken(teacher.username), null)
                    .andExpect(status().isOk()));
            JsonNode anRow = rosterRow(detail, an);
            assertThat(anRow.at("/status").asText()).isEqualTo("ABSENT_NOTIFIED");
            assertThat(anRow.at("/prefilled").asBoolean()).isTrue();
            assertThat(anRow.at("/absenceReason").asText()).isEqualTo("Ốm");
            assertThat(rosterRow(detail, binh).at("/status").isNull()).isTrue();
            assertThat(detail.at("/canMark").asBoolean()).isTrue();
        }

        @Test
        void familyCanWithdrawBeforeTheStart() throws Exception {
            NewTeacher teacher = createTeacher("0901000001");
            String clazz = createClass("Toán 9A", teacher.id, room1, 20, List.of(2, 4, 6), "18:00", "19:30", START, END);
            String an = createStudent("Nguyễn An");
            enroll(an, clazz);
            String family = familyToken(createFamilyAccount(an, "0912000001"));
            String monday = sessionOn(clazz, "2026-12-14");
            String notice = result(send(post("/family/students/" + an + "/absences"), family,
                    Map.of("sessionIds", List.of(monday)))).at("/0/id").asText();
            send(post("/family/absences/" + notice + "/cancel"), family, null)
                    .andExpect(jsonPath("$.result.status").value("CANCELLED"));

            clock.setInstant(at("2026-12-14", "18:10"));
            JsonNode detail = result(send(get("/teacher/sessions/" + monday), teacherToken(teacher.username), null));
            assertThat(rosterRow(detail, an).at("/prefilled").asBoolean()).isFalse();
        }
    }

    // ---------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("3. Attendance for a class of 20 takes one screen and one save")
    class TwentyStudents {

        @Test
        void oneRequestMarksTheWholeClass() throws Exception {
            NewTeacher teacher = createTeacher("0901000001");
            String clazz = createClass("Toán 9A", teacher.id, room1, 20, List.of(2, 4, 6), "18:00", "19:30", START, END);
            List<String> students = new ArrayList<>();
            for (int i = 1; i <= 20; i++) {
                String student = createStudent("Học sinh %02d".formatted(i));
                enroll(student, clazz);
                students.add(student);
            }
            String monday = sessionOn(clazz, "2026-12-14");
            clock.setInstant(at("2026-12-14", "18:05"));
            String token = teacherToken(teacher.username);
            assertThat(result(send(get("/teacher/sessions/" + monday), token, null)).at("/roster")).hasSize(20);

            // Everyone present except one late student: a single save.
            List<Map<String, Object>> items = new ArrayList<>();
            for (String s : students) {
                items.add(Map.of("studentId", s, "status", s.equals(students.get(3)) ? "LATE" : "PRESENT"));
            }
            JsonNode saved = result(send(put("/teacher/sessions/" + monday + "/attendance"), token, Map.of("items", items))
                    .andExpect(status().isOk()));
            assertThat(StreamSupport.stream(saved.at("/roster").spliterator(), false)
                    .filter(r -> r.at("/status").asText().equals("PRESENT")).count()).isEqualTo(19);
            assertThat(attendanceRepository.count()).isEqualTo(20);
        }
    }

    // ---------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("4. A teacher can't mark another teacher's session; after 24 hours only the Admin can change it")
    class AttendanceRights {

        @Test
        void otherTeacherRefused() throws Exception {
            NewTeacher owner = createTeacher("0901000001");
            NewTeacher other = createTeacher("0901000002");
            String clazz = createClass("Toán 9A", owner.id, room1, 20, List.of(2, 4, 6), "18:00", "19:30", START, END);
            String an = createStudent("Nguyễn An");
            enroll(an, clazz);
            String monday = sessionOn(clazz, "2026-12-14");
            clock.setInstant(at("2026-12-14", "18:05"));
            Map<String, Object> body = mark(an, "PRESENT");

            send(put("/teacher/sessions/" + monday + "/attendance"), teacherToken(other.username), body)
                    .andExpect(status().isForbidden());
            send(get("/teacher/sessions/" + monday), teacherToken(other.username), null)
                    .andExpect(status().isForbidden());
            send(put("/teacher/sessions/" + monday + "/attendance"), teacherToken(owner.username), body)
                    .andExpect(status().isOk());
            // Not before the session starts.
            send(put("/teacher/sessions/" + sessionOn(clazz, "2026-12-16") + "/attendance"),
                    teacherToken(owner.username), body)
                    .andExpect(jsonPath("$.code").value(1053));
        }

        @Test
        void substituteMarksClassTeacherDoesNot() throws Exception {
            NewTeacher owner = createTeacher("0901000001");
            NewTeacher sub = createTeacher("0901000002");
            String clazz = createClass("Toán 9A", owner.id, room1, 20, List.of(2, 4, 6), "18:00", "19:30", START, END);
            String an = createStudent("Nguyễn An");
            enroll(an, clazz);
            String monday = sessionOn(clazz, "2026-12-14");
            send(post("/admin/sessions/" + monday + "/substitute"), adminToken, Map.of("teacherId", sub.id))
                    .andExpect(status().isOk());
            clock.setInstant(at("2026-12-14", "18:05"));
            String subToken = teacherToken(sub.username);
            assertThat(dates(result(send(get("/teacher/sessions?from=2026-12-14&to=2026-12-14"), subToken, null))))
                    .containsExactly("2026-12-14");
            send(put("/teacher/sessions/" + monday + "/attendance"), teacherToken(owner.username), mark(an, "PRESENT"))
                    .andExpect(status().isForbidden());
            send(put("/teacher/sessions/" + monday + "/attendance"), subToken, mark(an, "PRESENT"))
                    .andExpect(status().isOk());
        }

        @Test
        void after24HoursOnlyAdmin() throws Exception {
            NewTeacher owner = createTeacher("0901000001");
            String clazz = createClass("Toán 9A", owner.id, room1, 20, List.of(2, 4, 6), "18:00", "19:30", START, END);
            String an = createStudent("Nguyễn An");
            enroll(an, clazz);
            String monday = sessionOn(clazz, "2026-12-14");
            clock.setInstant(at("2026-12-14", "18:05"));
            String token = teacherToken(owner.username);
            send(put("/teacher/sessions/" + monday + "/attendance"), token, mark(an, "PRESENT")).andExpect(status().isOk());

            // 24 hours after the end (19:30) the teacher can still change it...
            clock.setInstant(at("2026-12-15", "19:30"));
            send(put("/teacher/sessions/" + monday + "/attendance"), token, mark(an, "LATE")).andExpect(status().isOk());
            // ...one minute later not any more.
            clock.setInstant(at("2026-12-15", "19:31"));
            assertThat(result(send(get("/teacher/sessions/" + monday), token, null)).at("/canMark").asBoolean()).isFalse();
            send(put("/teacher/sessions/" + monday + "/attendance"), token, mark(an, "PRESENT"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value(1054));
            // The Admin still can, and every change is in the audit log.
            send(put("/admin/sessions/" + monday + "/attendance"), adminToken, mark(an, "PRESENT"))
                    .andExpect(status().isOk());
            assertThat(attendanceRepository.findBySessionIdAndStudentId(monday, an).orElseThrow().getStatus().name())
                    .isEqualTo("PRESENT");
            assertThat(auditLogRepository.findAll().stream()
                    .filter(a -> "attendances".equals(a.getTableName())).count()).isEqualTo(3);
        }
    }

    // ---------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("5. An unreported absence alerts every family account linked to the student")
    class AbsenceAlerts {

        @Test
        void everyLinkedAccountGetsOneAlert() throws Exception {
            NewTeacher teacher = createTeacher("0901000001");
            String clazz = createClass("Toán 9A", teacher.id, room1, 20, List.of(2, 4, 6), "18:00", "19:30", START, END);
            String an = createStudent("Nguyễn An");
            String binh = createStudent("Trần Bình");
            enroll(an, clazz);
            enroll(binh, clazz);
            String mother = createFamilyAccount(an, "0912000001");
            String father = createFamilyAccount(an, "0912000002");
            String binhParent = createFamilyAccount(binh, "0912000003");
            String monday = sessionOn(clazz, "2026-12-14");

            clock.setInstant(at("2026-12-14", "18:05"));
            String token = teacherToken(teacher.username);
            send(put("/teacher/sessions/" + monday + "/attendance"), token,
                    Map.of("items", List.of(Map.of("studentId", an, "status", "ABSENT_UNNOTIFIED"),
                            Map.of("studentId", binh, "status", "PRESENT"))))
                    .andExpect(status().isOk());
            // Saving again doesn't alert twice.
            send(put("/teacher/sessions/" + monday + "/attendance"), token, mark(an, "ABSENT_UNNOTIFIED"))
                    .andExpect(status().isOk());

            for (String parent : List.of(mother, father)) {
                String parentToken = familyToken(parent);
                send(get("/me/notifications/unread-count"), parentToken, null)
                        .andExpect(jsonPath("$.result.unread").value(1));
                JsonNode list = result(send(get("/me/notifications"), parentToken, null));
                assertThat(list.at("/items/0/type").asText()).isEqualTo("ABSENCE_ALERT");
                assertThat(list.at("/items/0/message").asText()).contains("Nguyễn An", "Toán 9A");
                send(post("/me/notifications/" + list.at("/items/0/id").asLong() + "/read"), parentToken, null)
                        .andExpect(status().isOk());
                send(get("/me/notifications/unread-count"), parentToken, null)
                        .andExpect(jsonPath("$.result.unread").value(0));
            }
            send(get("/me/notifications/unread-count"), familyToken(binhParent), null)
                    .andExpect(jsonPath("$.result.unread").value(0));

            // The family sees it in the month's attendance.
            JsonNode month = result(send(get("/family/students/" + an + "/attendance?month=2026-12"),
                    familyToken(mother), null));
            assertThat(month.at("/totals/absentUnnotified").asInt()).isEqualTo(1);
            assertThat(month.at("/records/0/status").asText()).isEqualTo("ABSENT_UNNOTIFIED");
        }
    }

    // ---------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("6. A third makeup in a month for one class, or a makeup into a full session, is refused")
    class Makeups {

        @Test
        void limitPerStudentPerClassPerMonth() throws Exception {
            String teacher = createTeacher("0901000001").id;
            String classA = createClass("Toán 9A", teacher, room1, 20, List.of(2, 4, 6), "18:00", "19:30", START, END);
            String classB = createClass("Toán 9B", teacher, room2, 20, List.of(3, 5), "18:00", "19:30", START, END);
            String an = createStudent("Nguyễn An");
            enroll(an, classA);
            String family = createFamilyAccount(an, "0912000001");
            String familyToken = familyToken(family);
            List<String> missed = List.of(sessionOn(classA, "2026-12-14"), sessionOn(classA, "2026-12-16"),
                    sessionOn(classA, "2026-12-18"), sessionOn(classA, "2027-01-04"));
            JsonNode notices = result(send(post("/family/students/" + an + "/absences"), familyToken,
                    Map.of("sessionIds", missed)));

            // Options: same subject, later, with a seat; the student's own class is not offered.
            JsonNode options = result(send(get("/admin/absence-notices/" + notices.at("/0/id").asText()
                    + "/makeup-options"), adminToken, null));
            assertThat(StreamSupport.stream(options.spliterator(), false).map(o -> o.at("/classId").asText()).distinct())
                    .containsExactly(classB);

            assignMakeup(notices.at("/0/id").asText(), sessionOn(classB, "2026-12-15")).andExpect(status().isOk());
            assignMakeup(notices.at("/1/id").asText(), sessionOn(classB, "2026-12-17")).andExpect(status().isOk());
            assignMakeup(notices.at("/2/id").asText(), sessionOn(classB, "2026-12-22"))
                    .andExpect(jsonPath("$.code").value(1059));
            // A January absence counts against January.
            assignMakeup(notices.at("/3/id").asText(), sessionOn(classB, "2026-12-22")).andExpect(status().isOk());

            // The guest is on the makeup session's list, and the family was told.
            JsonNode detail = result(send(get("/admin/sessions/" + sessionOn(classB, "2026-12-15")), adminToken, null));
            assertThat(rosterRow(detail, an).at("/guest").asBoolean()).isTrue();
            send(get("/me/notifications/unread-count"), familyToken, null).andExpect(jsonPath("$.result.unread").value(3));

            // Removing one frees the quota for the third.
            send(delete("/admin/absence-notices/" + notices.at("/1/id").asText() + "/makeup"), adminToken, null)
                    .andExpect(status().isOk());
            assignMakeup(notices.at("/2/id").asText(), sessionOn(classB, "2026-12-24")).andExpect(status().isOk());
        }

        @Test
        void fullSessionRefused() throws Exception {
            String teacher = createTeacher("0901000001").id;
            String small = id(send(post("/admin/rooms"), adminToken, Map.of("name", "P103", "capacity", 2)));
            String classA = createClass("Toán 9A", teacher, room1, 20, List.of(2, 4, 6), "18:00", "19:30", START, END);
            String classC = createClass("Toán 9C", teacher, small, 2, List.of(7), "09:00", "10:30", START, END);
            enroll(createStudent("Lê Chi"), classC);
            enroll(createStudent("Lê Dũng"), classC);
            String an = createStudent("Nguyễn An");
            enroll(an, classA);
            String notice = result(send(post("/family/students/" + an + "/absences"),
                    familyToken(createFamilyAccount(an, "0912000001")),
                    Map.of("sessionIds", List.of(sessionOn(classA, "2026-12-14"))))).at("/0/id").asText();

            assignMakeup(notice, sessionOn(classC, "2026-12-19")).andExpect(jsonPath("$.code").value(1060));
            assertThat(result(send(get("/admin/absence-notices/" + notice + "/makeup-options"), adminToken, null)))
                    .noneMatch(o -> o.at("/classId").asText().equals(classC));
        }

        @Test
        void onlyNotifiedAbsencesGetMakeups() throws Exception {
            NewTeacher owner = createTeacher("0901000001");
            String classA = createClass("Toán 9A", owner.id, room1, 20, List.of(2, 4, 6), "18:00", "19:30", START, END);
            String classB = createClass("Toán 9B", owner.id, room2, 20, List.of(3, 5), "18:00", "19:30", START, END);
            String an = createStudent("Nguyễn An");
            enroll(an, classA);
            String monday = sessionOn(classA, "2026-12-14");
            String notice = result(send(post("/family/students/" + an + "/absences"),
                    familyToken(createFamilyAccount(an, "0912000001")), Map.of("sessionIds", List.of(monday))))
                    .at("/0/id").asText();
            // The student came after all: the teacher marked them present, so no makeup.
            clock.setInstant(at("2026-12-14", "18:05"));
            send(put("/teacher/sessions/" + monday + "/attendance"), teacherToken(owner.username), mark(an, "PRESENT"))
                    .andExpect(status().isOk());
            assignMakeup(notice, sessionOn(classB, "2026-12-15")).andExpect(jsonPath("$.code").value(1061));
        }
    }

    // ---------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("7. The teaching report matches the DONE sessions")
    class TeachingReport {

        @Test
        void countsDoneSessionsForWhoeverTaughtThem() throws Exception {
            NewTeacher owner = createTeacher("0901000001");
            NewTeacher sub = createTeacher("0901000002");
            String clazz = createClass("Toán 9A", owner.id, room1, 20, List.of(2, 4, 6), "18:00", "19:30", START, END);
            String an = createStudent("Nguyễn An");
            enroll(an, clazz);
            send(post("/admin/sessions/" + sessionOn(clazz, "2026-12-18") + "/substitute"), adminToken,
                    Map.of("teacherId", sub.id)).andExpect(status().isOk());
            send(post("/admin/sessions/" + sessionOn(clazz, "2026-12-21") + "/cancel"), adminToken,
                    Map.of("reason", "Nghỉ lễ")).andExpect(status().isOk());

            String ownerToken = teacherToken(owner.username);
            String subToken = teacherToken(sub.username);
            Map<String, Object> content = Map.of("content", "Hệ phương trình bậc nhất");
            // Closing needs the session to have started.
            send(post("/teacher/sessions/" + sessionOn(clazz, "2026-12-14") + "/close"), ownerToken, content)
                    .andExpect(jsonPath("$.code").value(1053));
            clock.setInstant(at("2026-12-23", "20:00"));
            send(post("/teacher/sessions/" + sessionOn(clazz, "2026-12-14") + "/close"), ownerToken, content)
                    .andExpect(jsonPath("$.result.status").value("DONE"));
            send(post("/teacher/sessions/" + sessionOn(clazz, "2026-12-16") + "/close"), ownerToken, content)
                    .andExpect(status().isOk());
            send(post("/teacher/sessions/" + sessionOn(clazz, "2026-12-18") + "/close"), ownerToken, content)
                    .andExpect(status().isForbidden());
            send(post("/teacher/sessions/" + sessionOn(clazz, "2026-12-18") + "/close"), subToken, content)
                    .andExpect(status().isOk());
            send(post("/teacher/sessions/" + sessionOn(clazz, "2026-12-21") + "/close"), ownerToken, content)
                    .andExpect(jsonPath("$.code").value(1052));
            // 12-23 is held but not closed: not counted.

            JsonNode report = result(send(get("/admin/reports/teaching?month=2026-12"), adminToken, null)
                    .andExpect(status().isOk()));
            Map<String, Integer> done = new HashMap<>();
            report.at("/teachers").forEach(r -> done.put(r.at("/teacherId").asText(), r.at("/doneSessions").asInt()));
            assertThat(done).containsEntry(owner.id, 2).containsEntry(sub.id, 1);
            assertThat(done.values().stream().mapToLong(Integer::longValue).sum())
                    .isEqualTo(sessionRepository.findAll().stream().filter(s -> s.getStatus().name().equals("DONE")).count());
            send(get("/admin/reports/teaching?month=2027-01"), adminToken, null)
                    .andExpect(jsonPath("$.result.teachers[0].doneSessions").value(0));
            send(get("/admin/reports/teaching?month=2026-12"), ownerToken, null).andExpect(status().isForbidden());
        }

        @Test
        void attendanceRateReport() throws Exception {
            NewTeacher owner = createTeacher("0901000001");
            String clazz = createClass("Toán 9A", owner.id, room1, 20, List.of(2, 4, 6), "18:00", "19:30", START, END);
            String an = createStudent("Nguyễn An");
            String binh = createStudent("Trần Bình");
            enroll(an, clazz);
            enroll(binh, clazz);
            clock.setInstant(at("2026-12-14", "18:05"));
            send(put("/admin/sessions/" + sessionOn(clazz, "2026-12-14") + "/attendance"), adminToken,
                    Map.of("items", List.of(Map.of("studentId", an, "status", "PRESENT"),
                            Map.of("studentId", binh, "status", "ABSENT_UNNOTIFIED"))))
                    .andExpect(status().isOk());
            JsonNode report = result(send(get("/admin/reports/attendance?from=2026-12-01&to=2026-12-31"), adminToken, null));
            assertThat(report.at("/classes/0/counts/rate").asDouble()).isEqualTo(50.0);
            assertThat(report.at("/students")).hasSize(2);
        }
    }

    // ---------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("Class changes keep upcoming sessions in step")
    class ClassChanges {

        @Test
        void closingAClassCancelsUpcomingSessions() throws Exception {
            String teacher = createTeacher("0901000001").id;
            String clazz = createClass("Toán 9A", teacher, room1, 20, List.of(2, 4, 6), "18:00", "19:30", START, END);
            send(post("/admin/classes/" + clazz + "/close"), adminToken, null).andExpect(status().isOk());
            assertThat(sessions(clazz, "2026-12-01", "2027-01-31"))
                    .allMatch(s -> s.at("/status").asText().equals("CANCELLED"));
        }

        @Test
        void changingTheClassHoursUpdatesUpcomingSessions() throws Exception {
            String teacher = createTeacher("0901000001").id;
            String clazz = createClass("Toán 9A", teacher, room1, 20, List.of(2, 4, 6), "18:00", "19:30", START, END);
            String wednesday = sessionOn(clazz, "2026-12-16");
            send(post("/admin/sessions/" + wednesday + "/reschedule"), adminToken,
                    Map.of("date", "2026-12-17", "startTime", "17:00", "endTime", "18:00")).andExpect(status().isOk());

            // Same start, later end: sessions keep their ids and follow; the moved one keeps its own hours.
            String monday = sessionOn(clazz, "2026-12-14");
            send(put("/admin/classes/" + clazz), adminToken,
                    classBody("Toán 9A", teacher, room1, 20, List.of(2, 4, 6), "18:00", "20:00", START, END))
                    .andExpect(status().isOk());
            JsonNode sessions = sessions(clazz, "2026-12-14", "2027-01-08");
            assertThat(sessions).hasSize(12);
            assertThat(sessionOn(clazz, "2026-12-14")).isEqualTo(monday);
            for (JsonNode s : sessions) {
                assertThat(s.at("/endTime").asText()).startsWith(s.at("/id").asText().equals(wednesday) ? "18:00" : "20:00");
            }

            // Dropping Friday removes the Friday sessions that nothing points at.
            send(put("/admin/classes/" + clazz), adminToken,
                    classBody("Toán 9A", teacher, room1, 20, List.of(2, 4), "18:00", "20:00", START, END))
                    .andExpect(status().isOk());
            assertThat(sessions(clazz, "2026-12-14", "2027-01-08")).hasSize(8);
        }

        @Test
        void onHoldStudentLeavesTheRoster() throws Exception {
            NewTeacher owner = createTeacher("0901000001");
            String clazz = createClass("Toán 9A", owner.id, room1, 20, List.of(2, 4, 6), "18:00", "19:30", START, END);
            String an = createStudent("Nguyễn An");
            String enrollment = enroll(an, clazz);
            clock.setInstant(at("2026-12-15", "09:00"));
            send(post("/admin/enrollments/" + enrollment + "/hold"), adminToken, null).andExpect(status().isOk());
            JsonNode before = result(send(get("/admin/sessions/" + sessionOn(clazz, "2026-12-14")), adminToken, null));
            JsonNode after = result(send(get("/admin/sessions/" + sessionOn(clazz, "2026-12-16")), adminToken, null));
            assertThat(before.at("/roster")).hasSize(1);
            assertThat(after.at("/roster")).isEmpty();
        }
    }

    // ----- helpers -----

    record NewTeacher(String id, String username) {
    }

    private static Instant at(String date, String time) {
        return LocalDateTime.of(LocalDate.parse(date), java.time.LocalTime.parse(time)).atZone(VN).toInstant();
    }

    private static Map<String, Object> mark(String studentId, String status) {
        return Map.of("items", List.of(Map.of("studentId", studentId, "status", status)));
    }

    private ResultActions assignMakeup(String noticeId, String sessionId) throws Exception {
        return send(put("/admin/absence-notices/" + noticeId + "/makeup"), adminToken, Map.of("sessionId", sessionId));
    }

    private JsonNode sessions(String classId, String from, String to) throws Exception {
        return result(send(get("/admin/sessions").param("from", from).param("to", to).param("classId", classId),
                adminToken, null).andExpect(status().isOk()));
    }

    private String sessionOn(String classId, String date) throws Exception {
        JsonNode list = sessions(classId, date, date);
        assertThat(list).as("session of %s on %s", classId, date).hasSize(1);
        return list.at("/0/id").asText();
    }

    private static List<String> dates(JsonNode sessions) {
        return StreamSupport.stream(sessions.spliterator(), false).map(s -> s.at("/date").asText()).toList();
    }

    private static JsonNode rosterRow(JsonNode detail, String studentId) {
        return StreamSupport.stream(detail.at("/roster").spliterator(), false)
                .filter(r -> r.at("/studentId").asText().equals(studentId))
                .findFirst().orElseThrow();
    }

    private NewTeacher createTeacher(String phone) throws Exception {
        JsonNode created = result(send(post("/admin/teachers"), adminToken,
                Map.of("fullName", "GV " + phone, "phone", phone, "type", "PART_TIME", "subjectIds", List.of(math)))
                .andExpect(status().isOk()));
        return new NewTeacher(created.at("/teacher/id").asText(), created.at("/teacher/username").asText());
    }

    private String createClass(String name, String teacher, String room, int max, List<Integer> weekdays,
                               String start, String end, String startDate, String endDate) throws Exception {
        return id(send(post("/admin/classes"), adminToken,
                classBody(name, teacher, room, max, weekdays, start, end, startDate, endDate)));
    }

    private Map<String, Object> classBody(String name, String teacher, String room, int max, List<Integer> weekdays,
                                          String start, String end, String startDate, String endDate) {
        Map<String, Object> body = new HashMap<>();
        body.put("name", name);
        body.put("subjectId", math);
        body.put("levelId", grade9);
        body.put("teacherId", teacher);
        body.put("roomId", room);
        body.put("startDate", startDate);
        body.put("endDate", endDate);
        body.put("maxStudents", max);
        body.put("schedules", weekdays.stream()
                .map(day -> Map.<String, Object>of("weekday", day, "startTime", start, "endTime", end)).toList());
        return body;
    }

    private String createStudent(String name) throws Exception {
        return id(send(post("/admin/students"), adminToken,
                Map.of("fullName", name, "schoolId", leLoiSchool, "schoolGrade", "9")));
    }

    private String enroll(String student, String clazz) throws Exception {
        return result(send(post("/admin/enrollments"), adminToken,
                Map.of("studentId", student, "classId", clazz, "status", "ACTIVE"))
                .andExpect(status().isOk())).at("/id").asText();
    }

    /** A new FAMILY account linked to the student; returns its username. */
    private String createFamilyAccount(String student, String username) throws Exception {
        return result(send(post("/admin/students/" + student + "/accounts/new"), adminToken,
                Map.of("username", username)).andExpect(status().isOk())).at("/user/username").asText();
    }

    private String teacherToken(String username) throws Exception {
        return knownPasswordToken(username);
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
