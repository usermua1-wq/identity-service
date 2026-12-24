package com.devteria.identity_service;

import com.devteria.identity_service.entity.User;
import com.devteria.identity_service.enums.Role;
import com.devteria.identity_service.enums.UserStatus;
import com.devteria.identity_service.repository.*;
import com.devteria.identity_service.service.InvoiceOverdueTask;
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
 * Acceptance criteria of docs/spec/phase-4-hoc-phi.md, end to end on H2. Fees are paid ahead: the January invoice
 * charges January's scheduled sessions, and the February invoice settles what really happened in January.
 * <p>
 * January 2027: "Toán 9A" (Mon-Wed-Fri, 1.200.000 đ a month) has 13 sessions; "Lý 9B" (Tue-Thu, 150.000 đ a
 * session) has 8.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(Phase1AcceptanceTest.ClockConfig.class)
@DisplayName("Phase 4 acceptance criteria")
class Phase4AcceptanceTest {

    static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");
    static final String ADMIN = "admin.p4";
    static final String PASSWORD = "Password123";
    static final String START = "2026-12-14";
    static final String END = "2027-05-31";
    static final long MONTHLY = 1_200_000;
    static final long PER_SESSION = 150_000;

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired MutableClock clock;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired InvoiceOverdueTask overdueTask;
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
    NewTeacher teacher;
    String math;
    String physics;
    String grade9;
    String room1;
    String room2;
    /** Toán 9A, MONTHLY. */
    String mathClass;
    /** Lý 9B, PER_SESSION. */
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
        feePlan(mathClass, "MONTHLY", MONTHLY, "2026-12-01");
        feePlan(physicsClass, "PER_SESSION", PER_SESSION, "2026-12-01");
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
    @DisplayName("1. A student in 2 classes gets exactly 1 invoice a month, with 2 lines")
    class OneInvoicePerMonth {

        @Test
        void twoClassesOneInvoiceTwoLines() throws Exception {
            String an = createStudent("Nguyễn An");
            enroll(an, mathClass);
            enroll(an, physicsClass);

            JsonNode generated = generate("2027-01");
            assertThat(generated.at("/created").asInt()).isEqualTo(1);
            JsonNode invoice = onlyInvoice(an, "2027-01");
            assertThat(invoice.at("/invoice/status").asText()).isEqualTo("DRAFT");
            assertThat(invoice.at("/lines")).hasSize(2);
            JsonNode mathLine = line(invoice, "Toán 9A");
            assertThat(mathLine.at("/billableSessions").asInt()).isEqualTo(13);
            assertThat(mathLine.at("/plannedSessions").asInt()).isEqualTo(13);
            assertThat(mathLine.at("/amount").asLong()).isEqualTo(1_200_000);
            JsonNode physicsLine = line(invoice, "Lý 9B");
            assertThat(physicsLine.at("/billableSessions").asInt()).isEqualTo(8);
            assertThat(physicsLine.at("/amount").asLong()).isEqualTo(1_200_000);
            assertThat(invoice.at("/invoice/amountDue").asLong()).isEqualTo(2_400_000);

            // Running it again updates the same draft instead of making a second invoice.
            assertThat(generate("2027-01").at("/updated").asInt()).isEqualTo(1);
            assertThat(invoices("2027-01")).hasSize(1);

            // Issued: the family is told, and it isn't remade.
            clock.setInstant(at("2027-01-01", "08:00"));
            String family = familyToken(createFamilyAccount(an, "0912000001"));
            send(post("/admin/invoices/" + invoice.at("/invoice/id").asText() + "/issue"), adminToken, null)
                    .andExpect(jsonPath("$.result.status").value("ISSUED"))
                    .andExpect(jsonPath("$.result.dueDate").value("2027-01-11"));
            assertThat(generate("2027-01").at("/skipped").asInt()).isEqualTo(1);
            send(get("/me/notifications"), family, null)
                    .andExpect(jsonPath("$.result.items[0].type").value("INVOICE_ISSUED"));
        }
    }

    // ---------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("2. A session the center cancels without a makeup isn't charged; a session the student misses is")
    class CancelledSessions {

        @Test
        void cancelledBeforeBillingIsLeftOut() throws Exception {
            String an = createStudent("Nguyễn An");
            enroll(an, mathClass);
            enroll(an, physicsClass);
            cancel(sessionOn(mathClass, "2027-01-06"));
            cancel(sessionOn(physicsClass, "2027-01-07"));

            JsonNode invoice = onlyInvoice(an, generateAndFind("2027-01"));
            assertThat(line(invoice, "Toán 9A").at("/billableSessions").asInt()).isEqualTo(12);
            assertThat(line(invoice, "Toán 9A").at("/amount").asLong()).isEqualTo(1_108_000); // 1.200.000 × 12/13
            assertThat(line(invoice, "Lý 9B").at("/billableSessions").asInt()).isEqualTo(7);
            assertThat(line(invoice, "Lý 9B").at("/amount").asLong()).isEqualTo(1_050_000);
        }

        @Test
        void changesAfterIssuingAreSettledNextMonth() throws Exception {
            String an = createStudent("Nguyễn An");
            enroll(an, mathClass);
            enroll(an, physicsClass);
            generate("2027-01");
            clock.setInstant(at("2027-01-01", "08:00"));
            issueAll("2027-01");

            // During January: one Toán session cancelled and not made up, another cancelled but made up for
            // the whole class, and An misses a Lý session without telling anyone.
            clock.setInstant(at("2027-01-12", "18:10"));
            send(put("/teacher/sessions/" + sessionOn(physicsClass, "2027-01-12") + "/attendance"),
                    teacherToken(), Map.of("items", List.of(Map.of("studentId", an, "status", "ABSENT_UNNOTIFIED"))))
                    .andExpect(status().isOk());
            clock.setInstant(at("2027-01-19", "09:00"));
            cancel(sessionOn(mathClass, "2027-01-20"));
            cancel(sessionOn(mathClass, "2027-01-22"));
            send(post("/admin/classes/" + mathClass + "/sessions"), adminToken,
                    Map.of("date", "2027-01-23", "startTime", "09:00", "endTime", "10:30", "wholeClass", true))
                    .andExpect(status().isOk());

            clock.setInstant(at("2027-02-01", "08:00"));
            JsonNode february = onlyInvoice(an, generateAndFind("2027-02"));
            List<JsonNode> adjustments = lines(february, "ADJUSTMENT");
            // Only Toán changed: 12 of 13 sessions were held → 1.108.000 instead of 1.200.000.
            assertThat(adjustments).hasSize(1);
            assertThat(adjustments.get(0).at("/className").asText()).isEqualTo("Toán 9A");
            assertThat(adjustments.get(0).at("/period").asText()).isEqualTo("2027-01");
            assertThat(adjustments.get(0).at("/billableSessions").asInt()).isEqualTo(-1);
            assertThat(adjustments.get(0).at("/amount").asLong()).isEqualTo(-92_000);
            // February itself: Toán 12 sessions (full month), Lý 8 sessions.
            assertThat(lines(february, "CHARGE")).hasSize(2);
            assertThat(february.at("/invoice/total").asLong()).isEqualTo(1_200_000 + 1_200_000 - 92_000);
            // The unpaid January invoice is carried in as previous debt.
            assertThat(february.at("/invoice/previousDebt").asLong()).isEqualTo(2_400_000);
        }
    }

    // ---------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("3. Joining mid-month (monthly fee) is prorated by the sessions left; a trial isn't charged")
    class Proration {

        @Test
        void midMonthJoinAndTrial() throws Exception {
            String binh = createStudent("Trần Bình");
            send(post("/admin/enrollments"), adminToken,
                    Map.of("studentId", binh, "classId", mathClass, "joinedAt", "2027-01-13")).andExpect(status().isOk());
            String chi = createStudent("Lê Chi");
            String trial = result(send(post("/admin/enrollments"), adminToken,
                    Map.of("studentId", chi, "classId", mathClass, "trial", true))).at("/id").asText();

            JsonNode generated = generate("2027-01");
            assertThat(generated.at("/created").asInt()).isEqualTo(1);
            JsonNode binhInvoice = onlyInvoice(binh, "2027-01");
            // From 13/01: 13, 15, 18, 20, 22, 25, 27, 29 → 8 of 13 → 1.200.000 × 8/13 = 738.461,5 → 738.000
            assertThat(line(binhInvoice, "Toán 9A").at("/billableSessions").asInt()).isEqualTo(8);
            assertThat(line(binhInvoice, "Toán 9A").at("/amount").asLong()).isEqualTo(738_000);
            assertThat(invoicesOf(chi)).isEmpty();

            // Chi joins for real on 15/01: February charges February and settles 15–31/01 (7 sessions).
            clock.setInstant(at("2027-01-01", "08:00"));
            issueAll("2027-01");
            clock.setInstant(at("2027-01-15", "10:00"));
            send(post("/admin/enrollments/" + trial + "/activate"), adminToken, null).andExpect(status().isOk());
            clock.setInstant(at("2027-02-01", "08:00"));
            JsonNode chiFebruary = onlyInvoice(chi, generateAndFind("2027-02"));
            assertThat(lines(chiFebruary, "CHARGE").get(0).at("/amount").asLong()).isEqualTo(1_200_000);
            JsonNode settle = lines(chiFebruary, "ADJUSTMENT").get(0);
            assertThat(settle.at("/billableSessions").asInt()).isEqualTo(7);
            assertThat(settle.at("/amount").asLong()).isEqualTo(646_000); // 1.200.000 × 7/13 = 646.153,8
        }

        @Test
        void holdAndLeaveStopFees() throws Exception {
            String an = createStudent("Nguyễn An");
            String mathEnrollment = enroll(an, mathClass);
            String physicsEnrollment = enroll(an, physicsClass);
            generate("2027-01");
            clock.setInstant(at("2027-01-01", "08:00"));
            issueAll("2027-01");

            // BR-12: Toán on hold from 16/01, Lý left on 15/01.
            clock.setInstant(at("2027-01-16", "09:00"));
            send(post("/admin/enrollments/" + mathEnrollment + "/hold"), adminToken, null).andExpect(status().isOk());
            send(post("/admin/enrollments/" + physicsEnrollment + "/leave"), adminToken, Map.of("date", "2027-01-15"))
                    .andExpect(status().isOk());

            clock.setInstant(at("2027-02-01", "08:00"));
            JsonNode february = onlyInvoice(an, generateAndFind("2027-02"));
            assertThat(lines(february, "CHARGE")).isEmpty();
            Map<String, Long> settled = new HashMap<>();
            lines(february, "ADJUSTMENT").forEach(l -> settled.put(l.at("/className").asText(), l.at("/amount").asLong()));
            // Toán: 7 of 13 before the hold (1, 4, 6, 8, 11, 13, 15) → 646.000 instead of 1.200.000.
            // Lý: 4 of 8 before leaving (5, 7, 12, 14) → 600.000 instead of 1.200.000.
            assertThat(settled).containsEntry("Toán 9A", 646_000L - 1_200_000L).containsEntry("Lý 9B", -600_000L);
        }
    }

    // ---------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("4. A partial payment makes the invoice PARTIAL; the rest becomes next month's debt")
    class PartialPayments {

        @Test
        void partialThenCarriedToNextMonth() throws Exception {
            String an = createStudent("Nguyễn An");
            enroll(an, mathClass);
            enroll(an, physicsClass);
            String family = familyToken(createFamilyAccount(an, "0912000001"));
            String january = onlyInvoice(an, generateAndFind("2027-01")).at("/invoice/id").asText();
            clock.setInstant(at("2027-01-01", "08:00"));
            issueAll("2027-01");

            clock.setInstant(at("2027-01-05", "10:00"));
            JsonNode receipt = result(send(post("/admin/invoices/" + january + "/payments"), adminToken,
                    Map.of("amount", 1_000_000, "method", "CASH", "note", "Mẹ An đóng"))
                    .andExpect(status().isOk()));
            assertThat(receipt.at("/code").asText()).isEqualTo("BL00001");
            assertThat(receipt.at("/receivedByName").asText()).isEqualTo(ADMIN);
            send(get("/admin/payments/" + receipt.at("/id").asText()), adminToken, null)
                    .andExpect(jsonPath("$.result.amount").value(1_000_000));
            send(get("/admin/invoices/" + january), adminToken, null)
                    .andExpect(jsonPath("$.result.invoice.status").value("PARTIAL"))
                    .andExpect(jsonPath("$.result.invoice.remaining").value(1_400_000));
            // Never more than what is left.
            send(post("/admin/invoices/" + january + "/payments"), adminToken,
                    Map.of("amount", 1_400_001, "method", "TRANSFER"))
                    .andExpect(jsonPath("$.code").value(1072));

            // Past the due date: OVERDUE and one reminder.
            clock.setInstant(at("2027-01-12", "07:30"));
            assertThat(overdueTask.run()).isEqualTo(1);
            assertThat(overdueTask.run()).isZero();
            send(get("/admin/invoices/" + january), adminToken, null)
                    .andExpect(jsonPath("$.result.invoice.status").value("OVERDUE"));
            assertThat(StreamSupport.stream(result(send(get("/me/notifications"), family, null)).at("/items").spliterator(), false)
                    .filter(n -> n.at("/type").asText().equals("PAYMENT_REMINDER")).count()).isEqualTo(1);

            // February: the 1.400.000 left moves in, and January is locked.
            clock.setInstant(at("2027-02-01", "08:00"));
            String february = onlyInvoice(an, generateAndFind("2027-02")).at("/invoice/id").asText();
            JsonNode issued = result(send(post("/admin/invoices/" + february + "/issue"), adminToken, null));
            assertThat(issued.at("/previousDebt").asLong()).isEqualTo(1_400_000);
            assertThat(issued.at("/amountDue").asLong()).isEqualTo(1_200_000 + 1_200_000 + 1_400_000);
            send(get("/admin/invoices/" + january), adminToken, null)
                    .andExpect(jsonPath("$.result.invoice.locked").value(true));
            send(post("/admin/invoices/" + january + "/payments"), adminToken, Map.of("amount", 100_000, "method", "CASH"))
                    .andExpect(jsonPath("$.code").value(1071));

            // Debts count the newest invoice only, so nothing is counted twice.
            JsonNode debts = result(send(get("/admin/debts"), adminToken, null));
            assertThat(debts.at("/count").asInt()).isEqualTo(1);
            assertThat(debts.at("/total").asLong()).isEqualTo(3_800_000);
            assertThat(result(send(get("/admin/debts?classId=" + physicsClass), adminToken, null)).at("/count").asInt())
                    .isEqualTo(1);

            // Paying it all off.
            send(post("/admin/invoices/" + february + "/payments"), adminToken,
                    Map.of("amount", 3_800_000, "method", "TRANSFER"))
                    .andExpect(status().isOk());
            send(get("/admin/invoices/" + february), adminToken, null)
                    .andExpect(jsonPath("$.result.invoice.status").value("PAID"));
            assertThat(result(send(get("/admin/debts"), adminToken, null)).at("/count").asInt()).isZero();
            JsonNode revenue = internal("/internal/finance/revenue?month=2027-02");
            assertThat(revenue.at("/collected").asLong()).isEqualTo(3_800_000);
            assertThat(revenue.at("/billed").asLong()).isEqualTo(2_400_000);
            assertThat(revenue.at("/outstanding").asLong()).isZero();
        }
    }

    // ---------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("5. An invoice with payments can't be deleted; adjustments leave a trail")
    class NoDeleting {

        @Test
        void voidRefusedAdjustmentAudited() throws Exception {
            String an = createStudent("Nguyễn An");
            enroll(an, mathClass);
            String invoice = onlyInvoice(an, generateAndFind("2027-01")).at("/invoice/id").asText();
            clock.setInstant(at("2027-01-01", "08:00"));
            issueAll("2027-01");
            send(post("/admin/invoices/" + invoice + "/payments"), adminToken, Map.of("amount", 500_000, "method", "CASH"))
                    .andExpect(status().isOk());

            // There is no delete; voiding a paid invoice is refused.
            send(delete("/admin/invoices/" + invoice), adminToken, null).andExpect(status().isMethodNotAllowed());
            send(post("/admin/invoices/" + invoice + "/void"), adminToken, Map.of("reason", "Lập nhầm"))
                    .andExpect(jsonPath("$.code").value(1070));

            // An adjustment needs a reason and is in the audit log.
            send(post("/admin/invoices/" + invoice + "/lines"), adminToken,
                    Map.of("description", "Giảm học bổng", "amount", -200_000))
                    .andExpect(jsonPath("$.code").value(1020));
            JsonNode adjusted = result(send(post("/admin/invoices/" + invoice + "/lines"), adminToken,
                    Map.of("description", "Giảm học bổng", "amount", -200_000, "reason", "Học sinh giỏi kỳ I"))
                    .andExpect(status().isOk()));
            assertThat(adjusted.at("/invoice/amountDue").asLong()).isEqualTo(1_000_000);
            assertThat(adjusted.at("/invoice/remaining").asLong()).isEqualTo(500_000);
            assertThat(lines(adjusted, "MANUAL").get(0).at("/reason").asText()).isEqualTo("Học sinh giỏi kỳ I");
            assertThat(auditLogRepository.findAll().stream()
                    .filter(a -> "invoices".equals(a.getTableName()) && invoice.equals(a.getRecordId()))
                    .anyMatch(a -> a.getNewValue() != null && a.getNewValue().contains("Học sinh giỏi kỳ I")
                            && a.getOldValue() != null && a.getOldValue().contains("\"amountDue\":1200000")))
                    .isTrue();
            assertThat(auditLogRepository.findAll().stream().anyMatch(a -> "payments".equals(a.getTableName()))).isTrue();

            // An invoice without payments can be voided, with its reason kept.
            String bao = createStudent("Phạm Bảo");
            enroll(bao, mathClass);
            generate("2027-01");
            String draft = onlyInvoice(bao, "2027-01").at("/invoice/id").asText();
            send(post("/admin/invoices/" + draft + "/void"), adminToken, Map.of("reason", "Học sinh chuyển trung tâm"))
                    .andExpect(jsonPath("$.result.status").value("VOID"))
                    .andExpect(jsonPath("$.result.voidReason").value("Học sinh chuyển trung tâm"));
        }
    }

    // ---------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("6. A teacher calling fee APIs gets 403; a family sees only its own children's invoices")
    class Access {

        @Test
        void teacherForbiddenFamilyScoped() throws Exception {
            String an = createStudent("Nguyễn An");
            String binh = createStudent("Trần Bình");
            enroll(an, mathClass);
            enroll(binh, mathClass);
            String anFamily = familyToken(createFamilyAccount(an, "0912000001"));
            String binhFamily = familyToken(createFamilyAccount(binh, "0912000002"));
            generate("2027-01");
            String anInvoice = onlyInvoice(an, "2027-01").at("/invoice/id").asText();

            String teacherToken = teacherToken();
            send(get("/admin/invoices"), teacherToken, null).andExpect(status().isForbidden());
            send(get("/admin/invoices/" + anInvoice), teacherToken, null).andExpect(status().isForbidden());
            send(get("/admin/classes/" + mathClass + "/fee-plans"), teacherToken, null).andExpect(status().isForbidden());
            send(post("/admin/invoices/" + anInvoice + "/payments"), teacherToken, Map.of("amount", 1000, "method", "CASH"))
                    .andExpect(status().isForbidden());
            send(get("/admin/debts"), teacherToken, null).andExpect(status().isForbidden());
            send(get("/family/students/" + an + "/invoices"), teacherToken, null).andExpect(status().isForbidden());

            // Drafts are not shown to families.
            assertThat(result(send(get("/family/students/" + an + "/invoices"), anFamily, null))).isEmpty();
            send(get("/family/invoices/" + anInvoice), anFamily, null).andExpect(status().isForbidden());

            clock.setInstant(at("2027-01-01", "08:00"));
            issueAll("2027-01");
            JsonNode mine = result(send(get("/family/students/" + an + "/invoices"), anFamily, null));
            assertThat(mine).hasSize(1);
            JsonNode detail = result(send(get("/family/invoices/" + anInvoice), anFamily, null).andExpect(status().isOk()));
            assertThat(detail.at("/lines/0/billableSessions").asInt()).isEqualTo(13);
            assertThat(detail.at("/transfer/bankAccount").asText()).isEqualTo("0123456789");
            assertThat(detail.at("/transfer/note").asText()).isEqualTo("HP " + mine.at("/0/code").asText() + " HS00001");

            send(get("/family/students/" + an + "/invoices"), binhFamily, null).andExpect(status().isForbidden());
            send(get("/family/invoices/" + anInvoice), binhFamily, null).andExpect(status().isForbidden());
            send(get("/family/students/" + an + "/payments"), binhFamily, null).andExpect(status().isForbidden());
            send(get("/family/invoices/does-not-exist"), binhFamily, null).andExpect(status().isForbidden());
        }
    }

    // ---------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("7. The formula (discount, proration, previous debt) in whole đồng (see also FeeCalculatorTest)")
    class Formula {

        @Test
        void discountProrationAndDebtOnOneInvoice() throws Exception {
            String an = createStudent("Nguyễn An");
            String mathEnrollment = enroll(an, mathClass);
            send(post("/admin/enrollments"), adminToken, Map.of("studentId", an, "classId", physicsClass,
                    "joinedAt", "2027-01-19", "discountPercent", 15, "discountReason", "SIBLING"))
                    .andExpect(status().isOk());
            send(put("/admin/enrollments/" + mathEnrollment + "/discount"), adminToken,
                    Map.of("discountPercent", 10, "reason", "SCHOLARSHIP"))
                    .andExpect(jsonPath("$.result.discountReason").value("SCHOLARSHIP"));

            JsonNode invoice = onlyInvoice(an, generateAndFind("2027-01"));
            // Toán: 1.200.000, 10% → 120.000. Lý from 19/01: 19, 21, 26, 28 → 600.000, 15% → 90.000.
            assertThat(line(invoice, "Toán 9A").at("/discount").asLong()).isEqualTo(120_000);
            assertThat(line(invoice, "Lý 9B").at("/amount").asLong()).isEqualTo(600_000);
            assertThat(line(invoice, "Lý 9B").at("/discount").asLong()).isEqualTo(90_000);
            assertThat(invoice.at("/invoice/total").asLong()).isEqualTo(1_800_000);
            assertThat(invoice.at("/invoice/discount").asLong()).isEqualTo(210_000);
            assertThat(invoice.at("/invoice/amountDue").asLong()).isEqualTo(1_590_000);
            // Every amount is a whole number of thousands.
            assertThat(invoice.at("/lines")).allMatch(l -> l.at("/amount").asLong() % 1000 == 0
                    && l.at("/discount").asLong() % 1000 == 0);

            clock.setInstant(at("2027-01-01", "08:00"));
            issueAll("2027-01");
            String january = invoice.at("/invoice/id").asText();
            send(post("/admin/invoices/" + january + "/payments"), adminToken, Map.of("amount", 1_590_000, "method", "CASH"))
                    .andExpect(status().isOk());
            // An overpayment credit (a refund line) carries into February as negative debt.
            send(post("/admin/invoices/" + january + "/lines"), adminToken,
                    Map.of("description", "Hoàn tiền buổi nghỉ lễ", "amount", -50_000, "reason", "Trung tâm nghỉ 1 buổi"))
                    .andExpect(jsonPath("$.result.invoice.remaining").value(-50_000))
                    .andExpect(jsonPath("$.result.invoice.status").value("PAID"));
            clock.setInstant(at("2027-02-01", "08:00"));
            JsonNode february = onlyInvoice(an, generateAndFind("2027-02"));
            assertThat(february.at("/invoice/previousDebt").asLong()).isEqualTo(-50_000);
            // February: Toán 1.200.000 − 120.000; Lý 8 × 150.000 = 1.200.000 − 180.000; − 50.000 credit.
            assertThat(february.at("/invoice/amountDue").asLong()).isEqualTo(1_080_000 + 1_020_000 - 50_000);
        }
    }

    // ----- helpers -----

    /** Called by report-service, with the shared key. */
    private JsonNode internal(String url) throws Exception {
        return result(mockMvc.perform(get(url).header("X-Service-Key", "test-service-key-0123456789abcdef"))
                .andExpect(status().isOk()));
    }

    record NewTeacher(String id, String username) {
    }

    private static Instant at(String date, String time) {
        return LocalDateTime.of(LocalDate.parse(date), LocalTime.parse(time)).atZone(VN).toInstant();
    }

    private JsonNode generate(String period) throws Exception {
        return result(send(post("/admin/invoices/generate"), adminToken, Map.of("period", period))
                .andExpect(status().isOk()));
    }

    private String generateAndFind(String period) throws Exception {
        generate(period);
        return period;
    }

    private void issueAll(String period) throws Exception {
        send(post("/admin/invoices/issue-all"), adminToken, Map.of("period", period)).andExpect(status().isOk());
    }

    private JsonNode invoices(String period) throws Exception {
        return result(send(get("/admin/invoices").param("period", period), adminToken, null)).at("/items");
    }

    private List<JsonNode> invoicesOf(String studentId) throws Exception {
        List<JsonNode> list = new ArrayList<>();
        result(send(get("/admin/invoices").param("size", "100"), adminToken, null)).at("/items").forEach(i -> {
            if (i.at("/studentId").asText().equals(studentId) && !i.at("/status").asText().equals("VOID")) {
                list.add(i);
            }
        });
        return list;
    }

    /** The student's (not voided) invoice of that month, with lines. */
    private JsonNode onlyInvoice(String studentId, String period) throws Exception {
        List<JsonNode> mine = invoicesOf(studentId).stream()
                .filter(i -> i.at("/period").asText().equals(period)).toList();
        assertThat(mine).as("invoices of %s for %s", studentId, period).hasSize(1);
        return result(send(get("/admin/invoices/" + mine.get(0).at("/id").asText()), adminToken, null));
    }

    private static JsonNode line(JsonNode invoice, String className) {
        return StreamSupport.stream(invoice.at("/lines").spliterator(), false)
                .filter(l -> l.at("/kind").asText().equals("CHARGE") && l.at("/className").asText().equals(className))
                .findFirst().orElseThrow();
    }

    private static List<JsonNode> lines(JsonNode invoice, String kind) {
        return StreamSupport.stream(invoice.at("/lines").spliterator(), false)
                .filter(l -> l.at("/kind").asText().equals(kind)).toList();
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

    private void feePlan(String classId, String type, long price, String from) throws Exception {
        send(post("/admin/classes/" + classId + "/fee-plans"), adminToken,
                Map.of("type", type, "unitPrice", price, "effectiveFrom", from)).andExpect(status().isOk());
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
