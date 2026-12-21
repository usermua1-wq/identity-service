package com.devteria.identity_service;
import com.devteria.identity_service.service.AnnouncementService;
import com.devteria.identity_service.service.InvoiceOverdueTask;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import java.io.ByteArrayInputStream;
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
 * Acceptance criteria of docs/spec/phase-6-hoan-thien.md, end to end on H2. "Toán 9A" (Mon-Wed-Fri 18:00, from Monday
 * 14/12/2026) is taught by GV Hoa; "Lý 9B" (Tue-Thu) by GV Nam. An and Bình are in Toán 9A, Chi in Lý 9B; each has a
 * family account. Toán 9A charges 1.200.000 đ a month when a test needs invoices.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(Phase1AcceptanceTest.ClockConfig.class)
@DisplayName("Phase 6 acceptance criteria")
class Phase6AcceptanceTest {

    static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");
    static final String ADMIN = "admin.p6";
    static final String PASSWORD = "Password123";

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired MutableClock clock;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired AnnouncementService announcementService;
    @Autowired InvoiceOverdueTask invoiceOverdueTask;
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
    String math;
    String mathClass;
    String physicsClass;
    String an;
    String binh;
    String chi;
    String anFamily;
    String binhFamily;
    String chiFamily;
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
        math = id(send(post("/admin/subjects"), adminToken, Map.of("name", "Toán")));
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
        chi = createStudent("Lê Chi");
        enroll(an, mathClass);
        enroll(binh, mathClass);
        enroll(chi, physicsClass);
        anFamily = knownPasswordToken(createFamilyAccount(an, "0912000001"));
        binhFamily = knownPasswordToken(createFamilyAccount(binh, "0912000002"));
        chiFamily = knownPasswordToken(createFamilyAccount(chi, "0912000003"));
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
    @DisplayName("1. Class announcements reach only that class's families; \"còn nợ\" only families who owe")
    class Audience {

        @Test
        void classAndDebtors() throws Exception {
            // December invoices: An and Bình owe 1.200.000 đ each; Bình pays in full; then An leaves the class.
            issueDecemberInvoices();
            payInFull(binh);
            leave(an, "2026-12-13");

            JsonNode toClass = result(send(post("/admin/announcements"), adminToken,
                    announcement("Nghỉ Tết", "CLASS", mathClass, null)).andExpect(status().isOk()));
            assertThat(toClass.at("/recipients").asLong()).isEqualTo(1);
            assertThat(toClass.at("/scopeName").asText()).isEqualTo("Lớp Toán 9A");
            assertThat(announcementTitles(binhFamily)).containsExactly("Nghỉ Tết");
            assertThat(announcementTitles(anFamily)).isEmpty();   // left the class
            assertThat(announcementTitles(chiFamily)).isEmpty();  // another class
            assertThat(types(binhFamily)).contains("ANNOUNCEMENT");

            JsonNode toDebtors = result(send(post("/admin/announcements"), adminToken,
                    announcement("Nhắc học phí", "DEBTORS", null, null)).andExpect(status().isOk()));
            assertThat(toDebtors.at("/recipients").asLong()).isEqualTo(1);
            assertThat(announcementTitles(anFamily)).containsExactly("Nhắc học phí"); // left but still owes
            assertThat(announcementTitles(binhFamily)).containsExactly("Nghỉ Tết");
            assertThat(announcementTitles(chiFamily)).isEmpty();
        }

        @Test
        void subjectAndWholeCenter() throws Exception {
            result(send(post("/admin/announcements"), adminToken, announcement("Thi thử Toán", "SUBJECT", math, null)));
            assertThat(announcementTitles(anFamily)).containsExactly("Thi thử Toán");
            assertThat(announcementTitles(binhFamily)).containsExactly("Thi thử Toán");
            assertThat(announcementTitles(chiFamily)).isEmpty();

            JsonNode teachers = result(send(post("/admin/announcements"), adminToken,
                    announcement("Họp giáo viên", "ALL", null, "TEACHERS")));
            assertThat(teachers.at("/recipients").asLong()).isEqualTo(2);
            assertThat(announcementTitles(hoaToken)).containsExactly("Họp giáo viên");
            assertThat(announcementTitles(anFamily)).containsExactly("Thi thử Toán");

            JsonNode everyone = result(send(post("/admin/announcements"), adminToken,
                    announcement("Khai giảng", "ALL", null, "BOTH")));
            assertThat(everyone.at("/recipients").asLong()).isEqualTo(5);
            // ALL needs an audience.
            send(post("/admin/announcements"), adminToken, announcement("x", "ALL", null, null))
                    .andExpect(jsonPath("$.code").value(1088));
        }

        @Test
        void teacherOnlyToOwnClass() throws Exception {
            send(post("/teacher/announcements"), hoaToken, announcement("Bài tập Tết", "CLASS", physicsClass, null))
                    .andExpect(status().isForbidden());
            send(post("/teacher/announcements"), hoaToken, announcement("Nợ", "DEBTORS", null, null))
                    .andExpect(status().isForbidden());
            send(post("/teacher/announcements"), hoaToken, announcement("Toàn bộ", "ALL", null, "BOTH"))
                    .andExpect(status().isForbidden());
            JsonNode sent = result(send(post("/teacher/announcements"), hoaToken,
                    announcement("Bài tập Tết", "CLASS", mathClass, null)).andExpect(status().isOk()));
            assertThat(sent.at("/recipients").asLong()).isEqualTo(2);
            assertThat(announcementTitles(chiFamily)).isEmpty();
            // A teacher sees only their own announcements; the Admin sees all.
            assertThat(result(send(get("/teacher/announcements"), namToken, null)).at("/items")).isEmpty();
            assertThat(result(send(get("/admin/announcements"), adminToken, null)).at("/items")).hasSize(1);
            send(get("/teacher/announcements/" + sent.at("/id").asText()), namToken, null)
                    .andExpect(jsonPath("$.code").value(1087));
            // Families can't send.
            send(post("/teacher/announcements"), anFamily, announcement("x", "CLASS", mathClass, null))
                    .andExpect(status().isForbidden());
        }
    }

    // ---------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("2. Scheduled announcements go out on time and the read count is exact")
    class Scheduled {

        @Test
        void sentOnTimeWithReadStats() throws Exception {
            Map<String, Object> body = announcement("Họp phụ huynh", "CLASS", mathClass, null);
            body.put("scheduledAt", at("2026-12-12", "10:00").toString());
            body.put("requireAck", true);
            JsonNode created = result(send(post("/admin/announcements"), adminToken, body).andExpect(status().isOk()));
            String id = created.at("/id").asText();
            assertThat(created.at("/status").asText()).isEqualTo("SCHEDULED");

            clock.setInstant(at("2026-12-12", "09:59"));
            assertThat(announcementService.sendDue()).isZero();
            assertThat(notifications(anFamily)).isEmpty();
            assertThat(announcementTitles(anFamily)).isEmpty();

            clock.setInstant(at("2026-12-12", "10:00"));
            assertThat(announcementService.sendDue()).isEqualTo(1);
            assertThat(announcementService.sendDue()).isZero(); // never twice
            assertThat(types(anFamily)).containsExactly("ANNOUNCEMENT");
            JsonNode detail = result(send(get("/admin/announcements/" + id), adminToken, null));
            assertThat(detail.at("/announcement/status").asText()).isEqualTo("SENT");
            assertThat(Instant.parse(detail.at("/announcement/sentAt").asText())).isEqualTo(at("2026-12-12", "10:00"));
            assertThat(detail.at("/recipients")).hasSize(2);
            assertThat(stats(id)).containsExactly(2L, 0L, 0L);

            // An's family opens it, then confirms; reading twice counts once.
            send(post("/me/announcements/" + id + "/read"), anFamily, null).andExpect(status().isOk());
            send(post("/me/announcements/" + id + "/read"), anFamily, null).andExpect(status().isOk());
            assertThat(stats(id)).containsExactly(2L, 1L, 0L);
            assertThat(notifications(anFamily).get(0).at("/readAt").isNull()).isFalse(); // the bell agrees
            send(post("/me/announcements/" + id + "/ack"), anFamily, null)
                    .andExpect(jsonPath("$.result.ackAt").isNotEmpty());
            assertThat(stats(id)).containsExactly(2L, 1L, 1L);
            // Bình's family reads it from the bell: that counts too.
            long bell = notifications(binhFamily).get(0).at("/id").asLong();
            send(post("/me/notifications/" + bell + "/read"), binhFamily, null).andExpect(status().isOk());
            assertThat(stats(id)).containsExactly(2L, 2L, 1L);
            // Someone who didn't get it can't mark it.
            send(post("/me/announcements/" + id + "/read"), chiFamily, null).andExpect(jsonPath("$.code").value(1087));
            assertThat(stats(id)).containsExactly(2L, 2L, 1L);
        }

        @Test
        void cancelledBeforeSending() throws Exception {
            Map<String, Object> body = announcement("Đổi lịch", "CLASS", mathClass, null);
            body.put("scheduledAt", at("2026-12-13", "08:00").toString());
            String id = id(send(post("/admin/announcements"), adminToken, body));
            send(post("/admin/announcements/" + id + "/cancel"), adminToken, null)
                    .andExpect(jsonPath("$.result.status").value("CANCELLED"));
            clock.setInstant(at("2026-12-13", "08:05"));
            assertThat(announcementService.sendDue()).isZero();
            assertThat(announcementTitles(anFamily)).isEmpty();
            send(post("/admin/announcements/" + id + "/cancel"), adminToken, null)
                    .andExpect(jsonPath("$.code").value(1089));
        }
    }

    // ---------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("3. A family can't message a teacher who doesn't teach their child (BR-15)")
    class Messages {

        @Test
        void onlyTheirChildsTeachers() throws Exception {
            String hoaUser = userId(hoa.username);
            String namUser = userId(nam.username);
            String chiUser = userId("0912000003");

            // Chi's contacts: the center and GV Nam, not GV Hoa.
            List<String> contacts = new ArrayList<>();
            result(send(get("/me/contacts"), chiFamily, null)).forEach(c -> contacts.add(c.at("/userId").asText()));
            assertThat(contacts).contains(namUser, userId(ADMIN)).doesNotContain(hoaUser);

            send(post("/me/conversations"), chiFamily, Map.of("userId", hoaUser))
                    .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value(1090));
            send(post("/me/conversations"), hoaToken, Map.of("userId", chiUser))
                    .andExpect(jsonPath("$.code").value(1090));
            // Families don't message each other, teachers don't message teachers.
            send(post("/me/conversations"), chiFamily, Map.of("userId", userId("0912000001")))
                    .andExpect(jsonPath("$.code").value(1090));
            send(post("/me/conversations"), hoaToken, Map.of("userId", namUser))
                    .andExpect(jsonPath("$.code").value(1090));

            // Chi ↔ GV Nam works, with unread / read.
            String conv = id(send(post("/me/conversations"), chiFamily, Map.of("userId", namUser)));
            send(post("/me/conversations/" + conv + "/messages"), chiFamily, Map.of("content", "Chào thầy, cháu Chi xin nghỉ mai"))
                    .andExpect(status().isOk());
            assertThat(result(send(get("/me/conversations/unread-count"), namToken, null)).at("/unread").asLong()).isEqualTo(1);
            JsonNode page = result(send(get("/me/conversations/" + conv + "/messages"), namToken, null));
            assertThat(page.at("/items/0/content").asText()).isEqualTo("Chào thầy, cháu Chi xin nghỉ mai");
            assertThat(page.at("/items/0/mine").asBoolean()).isFalse();
            assertThat(result(send(get("/me/conversations/unread-count"), namToken, null)).at("/unread").asLong()).isZero();
            send(post("/me/conversations/" + conv + "/messages"), namToken, Map.of("content", "Thầy biết rồi")).andExpect(status().isOk());
            JsonNode mine = result(send(get("/me/conversations/" + conv + "/messages"), chiFamily, null));
            assertThat(mine.at("/items/1/readAt").isNull()).isFalse(); // Chi's own message, read by GV Nam
            // Opening the same pair again finds the same conversation.
            assertThat(id(send(post("/me/conversations"), namToken, Map.of("userId", chiUser)))).isEqualTo(conv);
            // Nobody else can read it.
            send(get("/me/conversations/" + conv + "/messages"), hoaToken, null).andExpect(jsonPath("$.code").value(1091));
            send(get("/me/conversations/" + conv + "/messages"), anFamily, null).andExpect(jsonPath("$.code").value(1091));

            // The Admin messages any family.
            String withAdmin = id(send(post("/me/conversations"), adminToken, Map.of("userId", chiUser)));
            send(post("/me/conversations/" + withAdmin + "/messages"), adminToken, Map.of("content", "Trung tâm xin chào"))
                    .andExpect(status().isOk());

            // Once Chi leaves GV Nam's class, the history stays but nobody can add to it.
            leave(chi, "2026-12-12");
            JsonNode list = result(send(get("/me/conversations"), chiFamily, null));
            JsonNode withNam = StreamSupport.stream(list.spliterator(), false)
                    .filter(c -> c.at("/id").asText().equals(conv)).findFirst().orElseThrow();
            assertThat(withNam.at("/canSend").asBoolean()).isFalse();
            send(post("/me/conversations/" + conv + "/messages"), chiFamily, Map.of("content", "Còn đó không ạ?"))
                    .andExpect(jsonPath("$.code").value(1090));
            assertThat(result(send(get("/me/conversations/" + conv + "/messages"), chiFamily, null)).at("/items")).hasSize(2);
            send(post("/me/conversations/" + withAdmin + "/messages"), chiFamily, Map.of("content", "Dạ cảm ơn"))
                    .andExpect(status().isOk());
        }
    }

    // ---------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("4. Every kind of alert shows in the notification center")
    class Alerts {

        @Test
        void allAlertTypes() throws Exception {
            issueDecemberInvoices(); // INVOICE_ISSUED, due 22/12

            // Absent without notice (PH-11).
            clock.setInstant(at("2026-12-14", "18:10"));
            String monday = sessionOn(mathClass, "2026-12-14");
            send(put("/teacher/sessions/" + monday + "/attendance"), hoaToken, Map.of("items", List.of(
                    Map.of("studentId", an, "status", "ABSENT_UNNOTIFIED"),
                    Map.of("studentId", binh, "status", "PRESENT")))).andExpect(status().isOk());

            // Low score.
            String test = createTest(hoaToken, mathClass, "Kiểm tra 15 phút", "2026-12-14", null);
            send(put("/teacher/tests/" + test + "/scores"), hoaToken, scores(an, 3)).andExpect(status().isOk());
            send(post("/teacher/tests/" + test + "/publish"), hoaToken, null).andExpect(status().isOk());

            // Homework not done on its due date.
            String hw = id(send(post("/teacher/classes/" + mathClass + "/homework"), hoaToken,
                    homework("Bài tập chương 1", "2026-12-16", null)));
            clock.setInstant(at("2026-12-16", "19:30"));
            send(put("/teacher/homework/" + hw + "/results"), hoaToken, Map.of("items", List.of(
                    Map.of("studentId", an, "status", "NOT_DONE")))).andExpect(status().isOk());

            // Fees: due soon (3 days ahead, once), then overdue.
            clock.setInstant(at("2026-12-18", "07:30"));
            assertThat(invoiceOverdueTask.remindDueSoon()).isZero(); // 4 days ahead: not yet
            clock.setInstant(at("2026-12-19", "07:30"));
            assertThat(invoiceOverdueTask.remindDueSoon()).isEqualTo(2);
            assertThat(invoiceOverdueTask.remindDueSoon()).isZero();
            clock.setInstant(at("2026-12-23", "07:30"));
            assertThat(invoiceOverdueTask.run()).isEqualTo(2);

            assertThat(types(anFamily)).containsExactlyInAnyOrder("INVOICE_ISSUED", "ABSENCE_ALERT", "LOW_SCORE",
                    "HOMEWORK_MISSED", "PAYMENT_DUE_SOON", "PAYMENT_REMINDER");
            assertThat(types(binhFamily)).containsExactlyInAnyOrder("INVOICE_ISSUED", "PAYMENT_DUE_SOON",
                    "PAYMENT_REMINDER");
            assertThat(result(send(get("/me/notifications/unread-count"), anFamily, null)).at("/unread").asLong())
                    .isEqualTo(6);
            assertThat(notifications(anFamily).stream().map(n -> n.at("/title").asText()))
                    .contains("Sắp đến hạn học phí: Nguyễn An");
        }
    }

    // ---------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("5. Revenue and debt reports match phase 4; the Excel files open")
    class Reports {

        @Test
        void matchPhase4AndExport() throws Exception {
            issueDecemberInvoices();
            pay(invoiceOf(an), 500_000);
            long binhPaid = payInFull(binh);

            JsonNode revenue = result(send(get("/admin/reports/revenue").param("month", "2026-12"), adminToken, null));
            JsonNode debts = result(send(get("/admin/debts"), adminToken, null));
            long billed = invoiceRepository.findAll().stream().mapToLong(i -> i.getAmountDue()).sum();
            assertThat(revenue.at("/billed").asLong()).isEqualTo(billed);
            assertThat(revenue.at("/collected").asLong()).isEqualTo(500_000 + binhPaid);
            assertThat(debts.at("/total").asLong()).isEqualTo(billed - 500_000 - binhPaid);
            assertThat(revenue.at("/outstanding").asLong()).isEqualTo(debts.at("/total").asLong());

            try (Workbook book = xlsx("revenue", Map.of("month", "2026-12"))) {
                Sheet s = book.getSheet("Doanh thu");
                assertThat((long) s.getRow(1).getCell(1).getNumericCellValue()).isEqualTo(billed);
                assertThat((long) s.getRow(2).getCell(1).getNumericCellValue()).isEqualTo(500_000 + binhPaid);
                assertThat((long) s.getRow(3).getCell(1).getNumericCellValue()).isEqualTo(debts.at("/total").asLong());
                assertThat(book.getSheet("Theo lớp").getRow(1).getCell(0).getStringCellValue()).isEqualTo("Toán 9A");
            }
            try (Workbook book = xlsx("debts", Map.of())) {
                Sheet s = book.getSheet("Công nợ");
                assertThat(s.getLastRowNum()).isEqualTo(2); // header, An, total
                assertThat(s.getRow(1).getCell(2).getStringCellValue()).isEqualTo("Nguyễn An");
                assertThat((long) s.getRow(1).getCell(6).getNumericCellValue()).isEqualTo(debts.at("/total").asLong());
                assertThat((long) s.getRow(2).getCell(6).getNumericCellValue()).isEqualTo(debts.at("/total").asLong());
            }
            try (Workbook book = xlsx("classes", Map.of())) {
                Sheet s = book.getSheet("Sĩ số lớp");
                assertThat(s.getRow(1).getCell(0).getStringCellValue()).isEqualTo("Lý 9B");
                assertThat(s.getRow(2).getCell(9).getNumericCellValue()).isEqualTo(18); // Toán 9A: 20 seats, 2 taken
            }
            try (Workbook book = xlsx("students", Map.of("month", "2026-12"))) {
                assertThat(book.getSheet("Học sinh mới").getLastRowNum()).isEqualTo(3);
            }
            xlsx("attendance", Map.of("from", "2026-12-01", "to", "2026-12-31")).close();
            xlsx("teaching", Map.of("month", "2026-12")).close();

            JsonNode classes = result(send(get("/admin/reports/classes"), adminToken, null));
            assertThat(classes.at("/seated").asLong()).isEqualTo(3);
            assertThat(classes.at("/capacity").asLong()).isEqualTo(40);

            send(get("/admin/reports/nope/export"), adminToken, null).andExpect(jsonPath("$.code").value(1092));
            send(get("/admin/reports/revenue/export").param("month", "2026-12"), hoaToken, null)
                    .andExpect(status().isForbidden());
        }

        @Test
        void newAndLeftStudents() throws Exception {
            leave(chi, "2026-12-12");
            JsonNode flow = result(send(get("/admin/reports/students").param("month", "2026-12"), adminToken, null));
            assertThat(flow.at("/newStudents")).hasSize(3);
            assertThat(flow.at("/leftStudents")).hasSize(1);
            assertThat(flow.at("/leftStudents/0/studentName").asText()).isEqualTo("Lê Chi");
            assertThat(flow.at("/leftStudents/0/classes").asText()).isEqualTo("Lý 9B");
            JsonNode january = result(send(get("/admin/reports/students").param("month", "2027-01"), adminToken, null));
            assertThat(january.at("/newStudents")).isEmpty();
        }
    }

    // ---------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("6. Changing a setting takes effect without changing code")
    class Settings {

        @Test
        void takeEffectAtOnce() throws Exception {
            JsonNode all = result(send(get("/admin/settings"), adminToken, null));
            assertThat(setting(all, "ATTENDANCE_EDIT_HOURS").at("/value").asInt()).isEqualTo(24);
            assertThat(setting(all, "ATTENDANCE_EDIT_HOURS").at("/changed").asBoolean()).isFalse();

            // BR-05: 30 hours after the session the teacher is too late...
            String monday = sessionOn(mathClass, "2026-12-14");
            clock.setInstant(at("2026-12-16", "01:30"));
            Map<String, Object> mark = Map.of("items", List.of(Map.of("studentId", an, "status", "PRESENT")));
            send(put("/teacher/sessions/" + monday + "/attendance"), hoaToken, mark)
                    .andExpect(jsonPath("$.code").value(1054));
            // ...until the Admin allows 48 hours.
            JsonNode changed = result(send(put("/admin/settings"), adminToken,
                    Map.of("values", Map.of("ATTENDANCE_EDIT_HOURS", 48, "INVOICE_DUE_DAYS", 5)))
                    .andExpect(status().isOk()));
            assertThat(setting(changed, "ATTENDANCE_EDIT_HOURS").at("/changed").asBoolean()).isTrue();
            send(put("/teacher/sessions/" + monday + "/attendance"), hoaToken, mark).andExpect(status().isOk());

            // Invoice due date: issue date + 5 days now.
            issueDecemberInvoices();
            assertThat(invoiceRepository.findAll().get(0).getDueDate()).isEqualTo(LocalDate.parse("2026-12-21"));

            // Out of range: refused, nothing changes.
            send(put("/admin/settings"), adminToken, Map.of("values", Map.of("INVOICE_DAY", 31, "LOW_SCORE_PERCENT", 60)))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value(1086));
            assertThat(setting(result(send(get("/admin/settings"), adminToken, null)), "LOW_SCORE_PERCENT")
                    .at("/value").asInt()).isEqualTo(50);

            // Back to the default.
            Map<String, Object> reset = new HashMap<>();
            reset.put("ATTENDANCE_EDIT_HOURS", null);
            assertThat(setting(result(send(put("/admin/settings"), adminToken, Map.of("values", reset))),
                    "ATTENDANCE_EDIT_HOURS").at("/value").asInt()).isEqualTo(24);
            send(put("/teacher/sessions/" + monday + "/attendance"), hoaToken, mark)
                    .andExpect(jsonPath("$.code").value(1054));

            // Audited (48, 5 days, back to 24), and Admin only.
            assertThat(auditLogRepository.findAll().stream().filter(a -> "app_settings".equals(a.getTableName())))
                    .hasSize(3);
            send(get("/admin/settings"), hoaToken, null).andExpect(status().isForbidden());
        }
    }

    // ---------------------------------------------------------------------------------------------

    private void issueDecemberInvoices() throws Exception {
        send(post("/admin/classes/" + mathClass + "/fee-plans"), adminToken,
                Map.of("type", "MONTHLY", "unitPrice", 1_200_000, "effectiveFrom", "2026-12-01")).andExpect(status().isOk());
        send(post("/admin/invoices/generate"), adminToken, Map.of("period", "2026-12")).andExpect(status().isOk());
        send(post("/admin/invoices/issue-all"), adminToken, Map.of("period", "2026-12"))
                .andExpect(jsonPath("$.result.issued").value(2));
    }

    private String invoiceOf(String student) {
        return invoiceRepository.findAll().stream().filter(i -> i.getStudent().getId().equals(student))
                .findFirst().orElseThrow().getId();
    }

    private long payInFull(String student) throws Exception {
        var invoice = invoiceRepository.findAll().stream().filter(i -> i.getStudent().getId().equals(student))
                .findFirst().orElseThrow();
        pay(invoice.getId(), invoice.getAmountDue());
        return invoice.getAmountDue();
    }

    private void pay(String invoice, long amount) throws Exception {
        send(post("/admin/invoices/" + invoice + "/payments"), adminToken, Map.of("amount", amount, "method", "CASH"))
                .andExpect(status().isOk());
    }

    private void leave(String student, String date) throws Exception {
        String enrollment = result(send(get("/admin/students/" + student + "/enrollments"), adminToken, null))
                .at("/0/id").asText();
        send(post("/admin/enrollments/" + enrollment + "/leave"), adminToken, Map.of("date", date))
                .andExpect(status().isOk());
    }

    private static Map<String, Object> announcement(String title, String scope, String ref, String audience) {
        Map<String, Object> body = new HashMap<>();
        body.put("title", title);
        body.put("content", "Nội dung: " + title);
        body.put("scope", scope);
        body.put("scopeRef", ref);
        body.put("audience", audience);
        return body;
    }

    private List<String> announcementTitles(String token) throws Exception {
        List<String> titles = new ArrayList<>();
        result(send(get("/me/announcements"), token, null)).at("/items").forEach(a -> titles.add(a.at("/title").asText()));
        return titles;
    }

    /** recipients, read, acknowledged. */
    private List<Long> stats(String id) throws Exception {
        JsonNode a = result(send(get("/admin/announcements/" + id), adminToken, null)).at("/announcement");
        return List.of(a.at("/recipients").asLong(), a.at("/read").asLong(), a.at("/acknowledged").asLong());
    }

    private String userId(String username) {
        return userRepository.findByUsername(username).orElseThrow().getId();
    }

    private static JsonNode setting(JsonNode all, String key) {
        return StreamSupport.stream(all.spliterator(), false).filter(s -> s.at("/key").asText().equals(key))
                .findFirst().orElseThrow();
    }

    private Workbook xlsx(String type, Map<String, String> params) throws Exception {
        MockHttpServletRequestBuilder request = get("/admin/reports/" + type + "/export");
        params.forEach(request::param);
        byte[] bytes = send(request, adminToken, null)
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("Content-Disposition", org.hamcrest.Matchers.containsString(".xlsx")))
                .andReturn().getResponse().getContentAsByteArray();
        return new XSSFWorkbook(new ByteArrayInputStream(bytes));
    }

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
