package com.devteria.identity_service;

import com.devteria.identity_service.entity.*;
import com.devteria.identity_service.enums.*;
import com.devteria.identity_service.repository.*;
import com.devteria.identity_service.service.InvoiceOverdueTask;
import com.devteria.identity_service.util.MutableClock;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Requests that arrive at the same moment (RowLocks, @Version): whatever the order, no rule is broken and no money is
 * lost. Runs on H2; {@link ConcurrentWritesMySqlTest} runs the same tests on a real MySQL.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(Phase1AcceptanceTest.ClockConfig.class)
@DisplayName("Concurrent writes")
class ConcurrentWritesTest {
    static final int THREADS = 8;
    static final int OK = 1000;

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired MutableClock clock;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired TransactionTemplate transactionTemplate;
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
    @Autowired RoomRepository roomRepository;

    String adminToken;
    Subject math;
    Level grade9;
    School school;
    Room room;

    @BeforeEach
    void setUp() throws Exception {
        clock.setInstant(Phase1AcceptanceTest.START);
        clean();
        userRepository.save(User.builder().username("admin.cc").passwordHash(passwordEncoder.encode("Password123"))
                .role(Role.ADMIN).status(UserStatus.ACTIVE).build());
        adminToken = call("/auth/login", Map.of("username", "admin.cc", "password", "Password123"))
                .at("/result/token").asText();
        math = subjectRepository.save(Subject.builder().name("Toán").build());
        grade9 = levelRepository.save(Level.builder().name("Lớp 9").build());
        school = schoolRepository.save(School.builder().name("THCS Lê Lợi").build());
        room = roomRepository.save(Room.builder().name("P101").capacity(20).build());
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

    @Test
    @DisplayName("One free seat, 8 students at once: exactly one gets it")
    void lastSeat() throws Exception {
        Clazz clazz = clazz("Toán 9A", teacher(1), room, 1);
        List<Student> students = students(THREADS);

        List<Integer> codes = atOnce(THREADS, i -> enroll(students.get(i), clazz));

        assertThat(codes).filteredOn(c -> c == OK).hasSize(1);
        assertThat(codes).filteredOn(c -> c == 1032).hasSize(THREADS - 1);
        assertThat(enrollmentRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("The same student enrolled 8 times at once: one enrollment")
    void sameStudentTwice() throws Exception {
        Clazz clazz = clazz("Toán 9A", teacher(1), room, 20);
        Student an = students(1).get(0);

        List<Integer> codes = atOnce(THREADS, i -> enroll(an, clazz));

        assertThat(codes).filteredOn(c -> c == OK).hasSize(1);
        assertThat(codes).filteredOn(c -> c == 1034).hasSize(THREADS - 1);
        assertThat(enrollmentRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("One student, two classes at the same hours, at once: only one enrollment")
    void clashingClasses() throws Exception {
        Clazz a = clazz("Toán 9A", teacher(1), room, 20);
        Clazz b = clazz("Toán 9B", teacher(2), roomRepository.save(Room.builder().name("P102").capacity(20).build()), 20);
        Student an = students(1).get(0);

        List<Integer> codes = atOnce(THREADS, i -> enroll(an, i % 2 == 0 ? a : b));

        assertThat(codes).filteredOn(c -> c == OK).hasSize(1);
        assertThat(enrollmentRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("Classes opened at once in one room at the same hours: only one opens")
    void sameRoom() throws Exception {
        List<TeachingRegistration> registrations = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            registrations.add(registrationRepository.save(TeachingRegistration.builder().teacher(teacher(i)).subject(math)
                    .level(grade9).startTime(LocalTime.of(18, 0)).endTime(LocalTime.of(19, 30))
                    .weekdays(new TreeSet<>(Set.of(2))).startDate(LocalDate.of(2026, 12, 14))
                    .endDate(LocalDate.of(2027, 1, 31)).build()));
        }

        List<Integer> codes = atOnce(THREADS, i -> call("/admin/classes", Map.of("name", "Lớp " + i,
                "registrationId", registrations.get(i).getId(), "roomId", room.getId(), "maxStudents", 10))
                .at("/code").asInt());

        assertThat(codes).filteredOn(c -> c == OK).hasSize(1);
        assertThat(codes).filteredOn(c -> c == 1031).hasSize(THREADS - 1);
        assertThat(classRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("8 payments of 200.000 đ at once on an invoice of 1.200.000 đ: 6 are taken, 2 refused, none lost")
    void payments() throws Exception {
        Invoice invoice = invoice(1_200_000, LocalDate.of(2027, 1, 10));

        List<Integer> codes = atOnce(THREADS, i -> pay(invoice, 200_000));

        assertThat(codes).filteredOn(c -> c == OK).hasSize(6);
        assertThat(codes).doesNotContain(9999);
        Invoice after = invoiceRepository.findById(invoice.getId()).orElseThrow();
        assertThat(after.getPaidAmount()).isEqualTo(1_200_000);
        assertThat(after.getStatus()).isEqualTo(InvoiceStatus.PAID);
        assertThat(paymentRepository.findAll()).extracting(Payment::getCode)
                .containsExactlyInAnyOrder("BL00001", "BL00002", "BL00003", "BL00004", "BL00005", "BL00006");
    }

    @Test
    @DisplayName("Payments while the overdue job runs: the job never overwrites the money paid")
    void paymentDuringOverdueJob() throws Exception {
        for (int round = 0; round < 10; round++) {
            Invoice invoice = invoice(1_000_000, LocalDate.of(2026, 12, 1));

            List<Integer> codes = atOnce(4, i -> {
                if (i == 0) {
                    overdueTask.run();
                    return OK;
                }
                return pay(invoice, 100_000);
            });

            assertThat(codes).containsOnly(OK);
            assertThat(invoiceRepository.findById(invoice.getId()).orElseThrow().getPaidAmount())
                    .as("round %d", round).isEqualTo(300_000);
        }
    }

    @Test
    @DisplayName("The month's invoices made 4 times at once: one invoice per student")
    void invoiceRuns() throws Exception {
        Clazz clazz = clazz("Toán 9A", teacher(1), room, 20);
        feePlanRepository.save(FeePlan.builder().clazz(clazz).type(FeeType.MONTHLY).unitPrice(1_000_000)
                .effectiveFrom(LocalDate.of(2026, 12, 1)).build());
        for (Student student : students(5)) {
            assertThat(enroll(student, clazz)).isEqualTo(OK);
        }

        List<Integer> codes = atOnce(4, i -> call("/admin/invoices/generate", Map.of("period", "2027-01"))
                .at("/code").asInt());

        assertThat(codes).containsOnly(OK);
        assertThat(invoiceRepository.count()).isEqualTo(5);
    }

    @Test
    @DisplayName("Students created at once get different codes")
    void studentCodes() throws Exception {
        List<Integer> codes = atOnce(THREADS, i -> call("/admin/students", Map.of("fullName", "Học sinh " + i,
                "schoolId", school.getId(), "schoolGrade", "9")).at("/code").asInt());

        assertThat(codes).containsOnly(OK);
        assertThat(studentRepository.findAll()).extracting(Student::getCode).doesNotHaveDuplicates().hasSize(THREADS);
    }

    @Test
    @DisplayName("Saving an outdated copy fails instead of overwriting (@Version)")
    void outdatedCopy() {
        Invoice invoice = invoice(1_000_000, LocalDate.of(2027, 1, 10));

        assertThatThrownBy(() -> transactionTemplate.executeWithoutResult(tx -> {
            Invoice mine = invoiceRepository.findById(invoice.getId()).orElseThrow();
            CompletableFuture.runAsync(() -> transactionTemplate.executeWithoutResult(other ->
                    invoiceRepository.findById(invoice.getId()).orElseThrow().setPaidAmount(400_000))).join();
            mine.setVoidReason("bản cũ");
        })).isInstanceOf(OptimisticLockingFailureException.class);

        assertThat(invoiceRepository.findById(invoice.getId()).orElseThrow().getPaidAmount()).isEqualTo(400_000);
    }

    // ----- helpers -----

    interface Action {
        int run(int i) throws Exception;
    }

    /** Runs the action n times, all released at the same moment; returns each result code. */
    private static List<Integer> atOnce(int n, Action action) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(n);
        try {
            CyclicBarrier barrier = new CyclicBarrier(n);
            List<Future<Integer>> futures = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                int index = i;
                futures.add(pool.submit(() -> {
                    barrier.await(20, TimeUnit.SECONDS);
                    return action.run(index);
                }));
            }
            List<Integer> codes = new ArrayList<>();
            for (Future<Integer> future : futures) {
                codes.add(future.get(60, TimeUnit.SECONDS));
            }
            return codes;
        } finally {
            pool.shutdownNow();
        }
    }

    private JsonNode call(String path, Object body) throws Exception {
        var request = post(path).contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body));
        if (adminToken != null && !path.startsWith("/auth/")) {
            request.header(AUTHORIZATION, "Bearer " + adminToken);
        }
        return objectMapper.readTree(mockMvc.perform(request).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8));
    }

    private int enroll(Student student, Clazz clazz) throws Exception {
        return call("/admin/enrollments", Map.of("studentId", student.getId(), "classId", clazz.getId()))
                .at("/code").asInt();
    }

    private int pay(Invoice invoice, long amount) throws Exception {
        return call("/admin/invoices/" + invoice.getId() + "/payments", Map.of("amount", amount, "method", "CASH"))
                .at("/code").asInt();
    }

    private Teacher teacher(int i) {
        User user = userRepository.save(User.builder().username("090900000" + i).passwordHash("x").fullName("GV " + i)
                .role(Role.TEACHER).status(UserStatus.ACTIVE).build());
        return teacherRepository.save(Teacher.builder().user(user).type(TeacherType.PART_TIME)
                .subjects(new HashSet<>(Set.of(math))).build());
    }

    private Clazz clazz(String name, Teacher teacher, Room in, int maxStudents) {
        Clazz clazz = Clazz.builder().name(name).subject(math).level(grade9).teacher(teacher).room(in)
                .startDate(LocalDate.of(2026, 12, 14)).endDate(LocalDate.of(2027, 5, 31)).maxStudents(maxStudents).build();
        clazz.getSchedules().add(ClassSchedule.builder().clazz(clazz).weekday(2)
                .startTime(LocalTime.of(18, 0)).endTime(LocalTime.of(19, 30)).build());
        return classRepository.save(clazz);
    }

    private List<Student> students(int n) {
        List<Student> students = new ArrayList<>();
        for (int i = 1; i <= n; i++) {
            students.add(student());
        }
        return students;
    }

    private Student student() {
        long next = studentRepository.count() + 1;
        return studentRepository.save(Student.builder().code("HS%05d".formatted(next)).fullName("Học sinh " + next)
                .school(school).status(StudentStatus.ACTIVE).build());
    }

    private Invoice invoice(long amount, LocalDate dueDate) {
        return invoiceRepository.save(Invoice.builder().code("PT%05d".formatted(invoiceRepository.count() + 1))
                .student(student()).period("2026-12").total(amount).amountDue(amount).dueDate(dueDate)
                .status(InvoiceStatus.ISSUED).issuedAt(Instant.now(clock)).build());
    }
}
