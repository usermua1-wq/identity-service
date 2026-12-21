package com.devteria.identity_service;

import com.devteria.identity_service.entity.AuditLog;
import com.devteria.identity_service.entity.User;
import com.devteria.identity_service.enums.Role;
import com.devteria.identity_service.enums.UserStatus;
import com.devteria.identity_service.repository.*;
import com.devteria.identity_service.configuration.DemoDataSeeder;
import com.devteria.identity_service.enums.SubjectGrade;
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
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.StreamSupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Acceptance criteria of docs/spec/phase-2-lop-hoc-sinh.md, end to end through the real security filter chain,
 * services and H2. Shares Phase1AcceptanceTest's clock (2026-12-12 09:00 in Vietnam), so both use one context.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(Phase1AcceptanceTest.ClockConfig.class)
@DisplayName("Phase 2 acceptance criteria")
class Phase2AcceptanceTest {

    static final String ADMIN = "admin.test";
    static final String PASSWORD = "Password123";
    static final String START = "2027-01-04"; // a Monday
    static final String END = "2027-05-31";
    static final List<Integer> MON_WED_FRI = List.of(2, 4, 6);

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
    @Autowired AutowireCapableBeanFactory beanFactory;
    @Autowired PlatformTransactionManager transactionManager;

    String adminToken;
    String math;
    String physics;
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
        physics = id(send(post("/admin/subjects"), adminToken, Map.of("name", "Vật lý")));
        grade9 = id(send(post("/admin/levels"), adminToken, Map.of("name", "Lớp 9")));
        leLoiSchool = id(send(post("/admin/schools"), adminToken, Map.of("name", "THCS Lê Lợi")));
        room1 = id(send(post("/admin/rooms"), adminToken, Map.of("name", "P101", "capacity", 20)));
        room2 = id(send(post("/admin/rooms"), adminToken, Map.of("name", "P102", "capacity", 20)));
    }

    /** Phase 1's test shares the database and deletes users, which the rows made here point to. */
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
    @DisplayName("1. A class meets Mon-Wed-Fri 18:00-19:30; a second class in the same room or with the same teacher at that time is refused (BR-04)")
    class ClassScheduleConflicts {

        @Test
        void createClassWithFixedSchedule() throws Exception {
            String teacher = createTeacher("0901000001", math).id;
            JsonNode created = result(send(post("/admin/classes"), adminToken,
                    classBody("Toán 9 – Ca tối A", math, teacher, room1, 20, slots(MON_WED_FRI, "18:00", "19:30")))
                    .andExpect(status().isOk()));
            assertThat(created.at("/status").asText()).isEqualTo("UPCOMING");
            assertThat(created.at("/schedules")).hasSize(3);
            assertThat(created.at("/schedules/0/weekday").asInt()).isEqualTo(2);
            assertThat(created.at("/schedules/0/startTime").asText()).startsWith("18:00");
            assertThat(created.at("/schedules/0/endTime").asText()).startsWith("19:30");
            assertThat(created.at("/teacher/fullName").asText()).isEqualTo("GV 0901000001");

            // From the start date on, the class is ACTIVE without anyone changing it.
            clock.setInstant(java.time.Instant.parse("2027-01-04T01:00:00Z"));
            send(get("/admin/classes/" + created.at("/id").asText()), adminToken, null)
                    .andExpect(jsonPath("$.result.status").value("ACTIVE"));
        }

        @Test
        void sameRoomAtTheSameTimeIsRefused() throws Exception {
            String teacherA = createTeacher("0901000001", math).id;
            String teacherB = createTeacher("0901000002", math).id;
            createClass("Toán 9A", math, teacherA, room1, 20, slots(MON_WED_FRI, "18:00", "19:30"));

            send(post("/admin/classes"), adminToken,
                    classBody("Toán 9B", math, teacherB, room1, 20, slots(List.of(4), "19:00", "20:30")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value(1031))
                    .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Toán 9A")))
                    .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("T4 18:00–19:30")));
            assertThat(classRepository.count()).isEqualTo(1);
        }

        @Test
        void sameTeacherAtTheSameTimeIsRefused() throws Exception {
            String teacherA = createTeacher("0901000001", math).id;
            createClass("Toán 9A", math, teacherA, room1, 20, slots(MON_WED_FRI, "18:00", "19:30"));

            send(post("/admin/classes"), adminToken,
                    classBody("Toán 9C", math, teacherA, room2, 20, slots(List.of(6), "17:00", "18:30")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value(1030));
        }

        @Test
        void noClashWhenTimesDaysOrDatesDontOverlap() throws Exception {
            String teacherA = createTeacher("0901000001", math).id;
            createClass("Toán 9A", math, teacherA, room1, 20, slots(MON_WED_FRI, "18:00", "19:30"));

            // Right after (19:30 is free again), on another day, or after the first class has ended.
            createClass("Toán 9 tối muộn", math, teacherA, room1, 20, slots(MON_WED_FRI, "19:30", "21:00"));
            createClass("Toán 9 thứ 3", math, teacherA, room1, 20, slots(List.of(3), "18:00", "19:30"));
            send(post("/admin/classes"), adminToken, classBody("Toán 9 hè", math, teacherA, room1, 20,
                    slots(MON_WED_FRI, "18:00", "19:30"), "2027-06-01", "2027-08-31"))
                    .andExpect(status().isOk());
            // A closed class doesn't block the slot.
            String other = createClass("Toán 9 cũ", math, teacherA, room2, 20, slots(List.of(7), "08:00", "09:30"));
            send(post("/admin/classes/" + other + "/close"), adminToken, null).andExpect(status().isOk());
            createClass("Toán 9 sáng T7", math, teacherA, room2, 20, slots(List.of(7), "08:00", "09:30"));
        }

        @Test
        void editingAClassIntoAClashIsRefused() throws Exception {
            String teacherA = createTeacher("0901000001", math).id;
            String teacherB = createTeacher("0901000002", math).id;
            createClass("Toán 9A", math, teacherA, room1, 20, slots(MON_WED_FRI, "18:00", "19:30"));
            String second = createClass("Toán 9B", math, teacherB, room2, 20, slots(MON_WED_FRI, "18:00", "19:30"));

            send(put("/admin/classes/" + second), adminToken,
                    classBody("Toán 9B", math, teacherB, room1, 20, slots(MON_WED_FRI, "18:00", "19:30")))
                    .andExpect(jsonPath("$.code").value(1031));
            // Teacher and hours come from the teaching registration: an edit changes only name, room and size.
            send(put("/admin/classes/" + second), adminToken,
                    Map.of("name", "Toán 9B (đổi tên)", "roomId", room2, "maxStudents", 18))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.result.name").value("Toán 9B (đổi tên)"))
                    .andExpect(jsonPath("$.result.teacher.id").value(teacherB));
        }

        @Test
        void otherClassRules() throws Exception {
            String teacherA = createTeacher("0901000001", math).id;
            // More seats than the room has.
            send(post("/admin/classes"), adminToken,
                    classBody("Toán 9A", math, teacherA, room1, 25, slots(MON_WED_FRI, "18:00", "19:30")))
                    .andExpect(jsonPath("$.code").value(1038));
            // A subject the teacher doesn't teach.
            send(post("/admin/classes"), adminToken,
                    classBody("Lý 9A", physics, teacherA, room1, 20, slots(MON_WED_FRI, "18:00", "19:30")))
                    .andExpect(jsonPath("$.code").value(1041));
            // A slot that ends before it starts, and a weekday out of range.
            send(post("/admin/classes"), adminToken,
                    classBody("Toán 9A", math, teacherA, room1, 20, slots(List.of(2), "19:30", "18:00")))
                    .andExpect(jsonPath("$.code").value(1037));
            send(post("/admin/classes"), adminToken,
                    classBody("Toán 9A", math, teacherA, room1, 20, slots(List.of(9), "18:00", "19:30")))
                    .andExpect(jsonPath("$.code").value(1037));
            // End before start.
            send(post("/admin/classes"), adminToken, classBody("Toán 9A", math, teacherA, room1, 20,
                    slots(MON_WED_FRI, "18:00", "19:30"), END, START))
                    .andExpect(jsonPath("$.code").value(1036));
        }
    }

    // ---------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("2. Enrolling in a full class or at a clashing time is refused with a clear message (BR-03)")
    class EnrollmentRules {

        @Test
        void fullClassIsRefused() throws Exception {
            String teacher = createTeacher("0901000001", math).id;
            String clazz = createClass("Toán 9A", math, teacher, room1, 2, slots(MON_WED_FRI, "18:00", "19:30"));
            String first = enroll(createStudent("An"), clazz);
            enroll(createStudent("Bình"), clazz);
            String third = createStudent("Chi");

            send(post("/admin/enrollments"), adminToken, Map.of("studentId", third, "classId", clazz))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value(1032))
                    .andExpect(jsonPath("$.message").value("Lớp \"Toán 9A\" đã đủ sĩ số (2/2 học sinh)."));

            // A student on hold frees the seat (decision 2026-12-12); coming back then needs a seat again.
            send(post("/admin/enrollments/" + first + "/hold"), adminToken, null).andExpect(status().isOk());
            enroll(third, clazz);
            send(post("/admin/enrollments/" + first + "/resume"), adminToken, null)
                    .andExpect(jsonPath("$.code").value(1032));
        }

        @Test
        void trialTakesASeat() throws Exception {
            String teacher = createTeacher("0901000001", math).id;
            String clazz = createClass("Toán 9A", math, teacher, room1, 1, slots(MON_WED_FRI, "18:00", "19:30"));
            send(post("/admin/enrollments"), adminToken,
                    Map.of("studentId", createStudent("An"), "classId", clazz, "trial", true))
                    .andExpect(jsonPath("$.result.status").value("TRIAL"));
            send(post("/admin/enrollments"), adminToken, Map.of("studentId", createStudent("Bình"), "classId", clazz))
                    .andExpect(jsonPath("$.code").value(1032));
        }

        @Test
        void clashingTimeIsRefused() throws Exception {
            String teacherA = createTeacher("0901000001", math).id;
            String teacherB = createTeacher("0901000002", physics).id;
            String mathClass = createClass("Toán 9A", math, teacherA, room1, 20, slots(MON_WED_FRI, "18:00", "19:30"));
            String physicsClass = createClass("Lý 9A", physics, teacherB, room2, 20, slots(List.of(4), "19:00", "20:30"));
            String student = createStudent("An");
            enroll(student, mathClass);

            long auditRows = auditLogRepository.count();
            send(post("/admin/enrollments"), adminToken, Map.of("studentId", student, "classId", physicsClass))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value(1033))
                    .andExpect(jsonPath("$.message").value(
                            "Học sinh An đang học lớp \"Toán 9A\" vào T4 18:00–19:30 (lớp đó học từ 04/01/2027 đến 31/05/2027), trùng giờ."));
            assertThat(auditLogRepository.count()).isEqualTo(auditRows);

            // A class on another day is fine.
            String late = createClass("Lý 9B", physics, teacherB, room2, 20, slots(List.of(5), "18:00", "19:30"));
            enroll(student, late);
        }

        @Test
        void sameClassTwiceIsRefused() throws Exception {
            String teacher = createTeacher("0901000001", math).id;
            String clazz = createClass("Toán 9A", math, teacher, room1, 20, slots(MON_WED_FRI, "18:00", "19:30"));
            String student = createStudent("An");
            enroll(student, clazz);
            send(post("/admin/enrollments"), adminToken, Map.of("studentId", student, "classId", clazz))
                    .andExpect(jsonPath("$.code").value(1034));
        }

        @Test
        void closedClassOrInactiveStudentIsRefused() throws Exception {
            String teacher = createTeacher("0901000001", math).id;
            String clazz = createClass("Toán 9A", math, teacher, room1, 20, slots(MON_WED_FRI, "18:00", "19:30"));
            String student = createStudent("An");
            String enrollment = enroll(student, clazz);

            // A student still in a class can't be made inactive.
            send(put("/admin/students/" + student), adminToken, studentBody("An", "INACTIVE"))
                    .andExpect(jsonPath("$.code").value(1045));

            // Closing the class ends the enrollments in it.
            send(post("/admin/classes/" + clazz + "/close"), adminToken, null)
                    .andExpect(jsonPath("$.result.status").value("CLOSED"));
            assertThat(enrollmentRepository.findById(enrollment).orElseThrow().getStatus().name()).isEqualTo("LEFT");
            send(post("/admin/enrollments"), adminToken, Map.of("studentId", createStudent("Bình"), "classId", clazz))
                    .andExpect(jsonPath("$.code").value(1035));

            send(put("/admin/students/" + student), adminToken, studentBody("An", "INACTIVE")).andExpect(status().isOk());
            String other = createClass("Toán 9B", math, teacher, room1, 20, slots(List.of(3), "18:00", "19:30"));
            send(post("/admin/enrollments"), adminToken, Map.of("studentId", student, "classId", other))
                    .andExpect(jsonPath("$.code").value(1042));
        }
    }

    // ---------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("3. A transfer keeps the old enrollment as history")
    class Transfer {

        @Test
        void transferKeepsHistory() throws Exception {
            String teacher = createTeacher("0901000001", math).id;
            String classA = createClass("Toán 9A", math, teacher, room1, 20, slots(MON_WED_FRI, "18:00", "19:30"));
            String classB = createClass("Toán 9B", math, teacher, room1, 20, slots(List.of(3, 5), "18:00", "19:30"));
            String student = createStudent("An");
            String old = result(send(post("/admin/enrollments"), adminToken,
                    Map.of("studentId", student, "classId", classA, "joinedAt", "2027-01-04", "discountPercent", 10)))
                    .at("/id").asText();

            JsonNode moved = result(send(post("/admin/enrollments/" + old + "/transfer"), adminToken,
                    Map.of("toClassId", classB, "date", "2027-02-01")).andExpect(status().isOk()));
            assertThat(moved.at("/classId").asText()).isEqualTo(classB);
            assertThat(moved.at("/status").asText()).isEqualTo("ACTIVE");
            assertThat(moved.at("/joinedAt").asText()).isEqualTo("2027-02-01");
            assertThat(moved.at("/transferredFromId").asText()).isEqualTo(old);
            assertThat(moved.at("/discountPercent").asInt()).isEqualTo(10);

            JsonNode history = result(send(get("/admin/students/" + student + "/enrollments"), adminToken, null));
            assertThat(history).hasSize(2);
            JsonNode oldRow = StreamSupport.stream(history.spliterator(), false)
                    .filter(e -> e.at("/id").asText().equals(old)).findFirst().orElseThrow();
            assertThat(oldRow.at("/classId").asText()).isEqualTo(classA);
            assertThat(oldRow.at("/status").asText()).isEqualTo("LEFT");
            assertThat(oldRow.at("/joinedAt").asText()).isEqualTo("2027-01-04");
            assertThat(oldRow.at("/leftAt").asText()).isEqualTo("2027-02-01");

            // Class A's current list no longer has the student; its history still does.
            assertThat(result(send(get("/admin/classes/" + classA + "/students"), adminToken, null))).isEmpty();
            assertThat(result(send(get("/admin/classes/" + classA + "/students?history=true"), adminToken, null)))
                    .hasSize(1);
            send(get("/admin/classes/" + classA), adminToken, null).andExpect(jsonPath("$.result.enrolledCount").value(0));
            send(get("/admin/classes/" + classB), adminToken, null).andExpect(jsonPath("$.result.enrolledCount").value(1));

            // The ended enrollment can't be transferred or ended again.
            send(post("/admin/enrollments/" + old + "/transfer"), adminToken, Map.of("toClassId", classB))
                    .andExpect(jsonPath("$.code").value(1043));
        }

        @Test
        void transferIntoAFullClassIsRefusedAndChangesNothing() throws Exception {
            String teacher = createTeacher("0901000001", math).id;
            String classA = createClass("Toán 9A", math, teacher, room1, 20, slots(MON_WED_FRI, "18:00", "19:30"));
            String classB = createClass("Toán 9B", math, teacher, room1, 1, slots(List.of(3), "18:00", "19:30"));
            enroll(createStudent("Bình"), classB);
            String old = enroll(createStudent("An"), classA);

            send(post("/admin/enrollments/" + old + "/transfer"), adminToken, Map.of("toClassId", classB))
                    .andExpect(jsonPath("$.code").value(1032));
            assertThat(enrollmentRepository.findById(old).orElseThrow().getStatus().name()).isEqualTo("ACTIVE");
        }
    }

    // ---------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("4. Teacher A can't read teacher B's classes or students")
    class TeacherScope {

        @Test
        void teacherSeesOnlyOwnClassesAndStudents() throws Exception {
            NewTeacher a = createTeacher("0901000001", math);
            NewTeacher b = createTeacher("0901000002", math);
            String classA = createClass("Toán 9A", math, a.id, room1, 20, slots(MON_WED_FRI, "18:00", "19:30"));
            String classB = createClass("Toán 9B", math, b.id, room2, 20, slots(MON_WED_FRI, "18:00", "19:30"));
            String studentA = createStudent("An");
            String studentB = createStudent("Bình");
            String enrollmentA = enroll(studentA, classA);
            send(put("/admin/enrollments/" + enrollmentA + "/discount"), adminToken, Map.of("discountPercent", 15))
                    .andExpect(status().isOk());
            enroll(studentB, classB);
            String tokenA = teacherToken(a.username);

            JsonNode mine = result(send(get("/teacher/classes"), tokenA, null).andExpect(status().isOk()));
            assertThat(mine).hasSize(1);
            assertThat(mine.at("/0/id").asText()).isEqualTo(classA);

            JsonNode students = result(send(get("/teacher/classes/" + classA + "/students"), tokenA, null)
                    .andExpect(status().isOk()));
            assertThat(students).hasSize(1);
            assertThat(students.at("/0/studentId").asText()).isEqualTo(studentA);
            // Teachers never see fees or discounts.
            assertThat(students.at("/0").has("discountPercent")).isFalse();

            send(get("/teacher/classes/" + classB), tokenA, null)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value(1006));
            send(get("/teacher/classes/" + classB + "/students"), tokenA, null)
                    .andExpect(status().isForbidden());
            // An id that doesn't exist answers the same way, so ids can't be probed.
            send(get("/teacher/classes/no-such-class/students"), tokenA, null).andExpect(status().isForbidden());

            // Admin and family APIs are closed to teachers.
            send(get("/admin/classes"), tokenA, null).andExpect(status().isForbidden());
            send(get("/admin/students/" + studentB), tokenA, null).andExpect(status().isForbidden());
            send(get("/family/students/" + studentB), tokenA, null).andExpect(status().isForbidden());
        }

        @Test
        void teacherCanReadOwnProfileAndTheCatalog() throws Exception {
            NewTeacher a = createTeacher("0901000001", math);
            String tokenA = teacherToken(a.username);
            send(get("/teacher/profile"), tokenA, null)
                    .andExpect(jsonPath("$.result.id").value(a.id))
                    .andExpect(jsonPath("$.result.subjects[0].name").value("Toán"));
            send(get("/teacher/subjects"), tokenA, null).andExpect(jsonPath("$.result.length()").value(2));
            send(get("/teacher/rooms"), tokenA, null).andExpect(jsonPath("$.result.length()").value(2));
            send(post("/admin/subjects"), tokenA, Map.of("name", "Hóa")).andExpect(status().isForbidden());
        }
    }

    // ---------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("5. A FAMILY account linked to 2 students sees both and no other student")
    class FamilyScope {

        @Test
        void familySeesOnlyLinkedStudents() throws Exception {
            NewTeacher teacher = createTeacher("0901000001", math);
            String clazz = createClass("Toán 9A", math, teacher.id, room1, 20, slots(MON_WED_FRI, "18:00", "19:30"));
            String other = createClass("Toán 9B", math, teacher.id, room1, 20, slots(List.of(3), "18:00", "19:30"));
            String first = createStudent("An", "0912345678");
            String second = createStudent("Bảo", "0912 345 678");
            String stranger = createStudent("Chi", "0987654321");
            enroll(first, clazz);
            enroll(stranger, other);

            // The first child gets a new account with the parent phone as username...
            JsonNode account = result(send(post("/admin/students/" + first + "/accounts/new"), adminToken, Map.of())
                    .andExpect(status().isOk()));
            assertThat(account.at("/user/username").asText()).isEqualTo("0912345678");
            assertThat(account.at("/user/role").asText()).isEqualTo("FAMILY");
            String userId = account.at("/user/id").asText();
            // ...and the sibling finds that account by the same phone instead of creating another one.
            JsonNode suggestions = result(send(get("/admin/students/" + second + "/account-suggestions"), adminToken, null));
            assertThat(suggestions).hasSize(1);
            assertThat(suggestions.at("/0/id").asText()).isEqualTo(userId);
            send(post("/admin/students/" + second + "/accounts/new"), adminToken, Map.of())
                    .andExpect(jsonPath("$.code").value(1001));
            send(post("/admin/students/" + second + "/accounts"), adminToken, Map.of("userId", userId))
                    .andExpect(status().isOk());
            send(post("/admin/students/" + second + "/accounts"), adminToken, Map.of("userId", userId))
                    .andExpect(jsonPath("$.code").value(1047));
            // A student has one family account at most (beyond the spec): unlink it before linking another.
            JsonNode otherParent = result(send(post("/admin/students/" + stranger + "/accounts/new"), adminToken,
                    Map.of("username", "0977777777")).andExpect(status().isOk()));
            String otherUserId = otherParent.at("/user/id").asText();
            send(post("/admin/students/" + second + "/accounts"), adminToken, Map.of("userId", otherUserId))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value(1097));
            send(post("/admin/students/" + first + "/accounts/new"), adminToken, Map.of("username", "0966666666"))
                    .andExpect(jsonPath("$.code").value(1097));

            String token = familyToken("0912345678");
            JsonNode children = result(send(get("/family/students"), token, null).andExpect(status().isOk()));
            assertThat(children).hasSize(2);
            assertThat(List.of(children.at("/0/id").asText(), children.at("/1/id").asText()))
                    .containsExactlyInAnyOrder(first, second);
            assertThat(children.at("/0").has("note")).isFalse();

            JsonNode classes = result(send(get("/family/students/" + first + "/classes"), token, null)
                    .andExpect(status().isOk()));
            assertThat(classes).hasSize(1);
            assertThat(classes.at("/0/className").asText()).isEqualTo("Toán 9A");
            assertThat(classes.at("/0/teacherName").asText()).isEqualTo("GV 0901000001");
            assertThat(classes.at("/0/roomName").asText()).isEqualTo("P101");
            assertThat(classes.at("/0/subjectName").asText()).isEqualTo("Toán");
            assertThat(classes.at("/0/startDate").asText()).isEqualTo(START);
            assertThat(classes.at("/0/endDate").asText()).isEqualTo(END);
            assertThat(classes.at("/0").has("discountPercent")).isFalse();
            send(get("/family/students/" + second), token, null).andExpect(status().isOk());

            send(get("/family/students/" + stranger), token, null)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value(1006));
            send(get("/family/students/" + stranger + "/classes"), token, null).andExpect(status().isForbidden());
            send(get("/teacher/classes"), token, null).andExpect(status().isForbidden());
            send(get("/admin/students"), token, null).andExpect(status().isForbidden());

            // Unlinking takes the access away at once.
            send(delete("/admin/students/" + second + "/accounts/" + userId), adminToken, null).andExpect(status().isOk());
            send(get("/family/students/" + second), token, null).andExpect(status().isForbidden());
        }

        @Test
        void onlyFamilyAccountsCanBeLinked() throws Exception {
            NewTeacher teacher = createTeacher("0901000001", math);
            String student = createStudent("An");
            send(post("/admin/students/" + student + "/accounts"), adminToken, Map.of("userId", teacher.userId))
                    .andExpect(jsonPath("$.code").value(1046));
        }
    }

    // ---------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("6. Every change is written to the audit log")
    class AuditTrail {

        @Test
        void everyChangeIsAudited() throws Exception {
            NewTeacher a = createTeacher("0901000001", math);
            NewTeacher b = createTeacher("0901000002", math);
            String classA = createClass("Toán 9A", math, a.id, room1, 20, slots(MON_WED_FRI, "18:00", "19:30"));
            String classB = createClass("Toán 9B", math, b.id, room2, 20, slots(List.of(3), "18:00", "19:30"));
            send(put("/admin/classes/" + classA), adminToken,
                    classBody("Toán 9A (đổi tên)", math, a.id, room1, 18, slots(MON_WED_FRI, "18:00", "19:30")))
                    .andExpect(status().isOk());
            String student = createStudent("An");
            send(put("/admin/students/" + student), adminToken, studentBody("An Nguyễn", null)).andExpect(status().isOk());
            String enrollment = enroll(student, classA);
            send(post("/admin/enrollments/" + enrollment + "/transfer"), adminToken, Map.of("toClassId", classB))
                    .andExpect(status().isOk());
            send(post("/admin/students/" + student + "/accounts/new"), adminToken, Map.of("username", "0933333333"))
                    .andExpect(status().isOk());
            send(put("/admin/subjects/" + physics), adminToken, Map.of("name", "Lý")).andExpect(status().isOk());
            String chemistry = id(send(post("/admin/subjects"), adminToken, Map.of("name", "Hóa")));
            send(delete("/admin/subjects/" + chemistry), adminToken, null).andExpect(status().isOk());
            send(put("/admin/rooms/" + room2), adminToken, Map.of("name", "P102", "capacity", 25)).andExpect(status().isOk());
            send(put("/admin/levels/" + grade9), adminToken, Map.of("name", "Lớp 9 (THCS)")).andExpect(status().isOk());
            send(post("/admin/classes/" + classB + "/close"), adminToken, null).andExpect(status().isOk());

            Set<String> rows = new HashSet<>();
            for (AuditLog log : auditLogRepository.findAll()) {
                rows.add(log.getTableName() + ":" + log.getAction());
                assertThat(log.getUserId()).isNotNull();
                assertThat(log.getCreatedAt()).isNotNull();
            }
            assertThat(rows).contains(
                    "subjects:CREATE", "subjects:UPDATE", "subjects:DELETE",
                    "levels:CREATE", "levels:UPDATE",
                    "rooms:CREATE", "rooms:UPDATE",
                    "users:CREATE", "teachers:CREATE",
                    "classes:CREATE", "classes:UPDATE", "classes:CLOSE",
                    "students:CREATE", "students:UPDATE",
                    "enrollments:CREATE", "enrollments:UPDATE",
                    "account_students:LINK");

            // Old and new values are recorded: the class rename shows both names.
            AuditLog rename = auditLogRepository.findAll().stream()
                    .filter(l -> l.getTableName().equals("classes") && l.getAction().equals("UPDATE")
                            && l.getRecordId().equals(classA))
                    .findFirst().orElseThrow();
            assertThat(json(rename.getOldValue()).at("/name").asText()).isEqualTo("Toán 9A");
            assertThat(json(rename.getNewValue()).at("/name").asText()).isEqualTo("Toán 9A (đổi tên)");
            assertThat(json(rename.getNewValue()).at("/maxStudents").asInt()).isEqualTo(18);
        }

        @Test
        void teacherWhoStopsNeedsAReplacementForOpenClasses() throws Exception {
            NewTeacher a = createTeacher("0901000001", math);
            NewTeacher b = createTeacher("0901000002", math);
            NewTeacher busy = createTeacher("0901000003", math);
            String classA = createClass("Toán 9A", math, a.id, room1, 20, slots(MON_WED_FRI, "18:00", "19:30"));
            createClass("Toán 9C", math, busy.id, room2, 20, slots(List.of(2), "18:00", "19:30"));

            send(post("/admin/teachers/" + a.id + "/deactivate"), adminToken, Map.of())
                    .andExpect(jsonPath("$.code").value(1044))
                    .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Toán 9A")));
            // The replacement must be free at those times (BR-04).
            send(post("/admin/teachers/" + a.id + "/deactivate"), adminToken,
                    Map.of("replacements", Map.of(classA, busy.id)))
                    .andExpect(jsonPath("$.code").value(1030));

            send(post("/admin/teachers/" + a.id + "/deactivate"), adminToken,
                    Map.of("replacements", Map.of(classA, b.id)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.result.status").value("INACTIVE"))
                    .andExpect(jsonPath("$.result.accountStatus").value("LOCKED"));
            send(get("/admin/classes/" + classA), adminToken, null)
                    .andExpect(jsonPath("$.result.teacher.id").value(b.id));
            User lockedUser = userRepository.findByUsername(a.username).orElseThrow();
            lockedUser.setPasswordHash(passwordEncoder.encode(PASSWORD));
            userRepository.save(lockedUser);
            login(a.username, PASSWORD).andExpect(jsonPath("$.code").value(1010));
            assertThat(teacherRepository.count()).isEqualTo(3); // kept, not deleted (BR-14)

            Set<String> rows = new HashSet<>();
            auditLogRepository.findAll().forEach(l -> rows.add(l.getTableName() + ":" + l.getAction()));
            assertThat(rows).contains("teachers:DEACTIVATE", "users:LOCK", "classes:UPDATE");

            // An inactive teacher can't get a new class.
            send(post("/admin/classes"), adminToken,
                    classBody("Toán 9D", math, a.id, room1, 20, slots(List.of(7), "08:00", "09:30")))
                    .andExpect(jsonPath("$.code").value(1040));
        }
    }

    // ---------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("Admin lists and searches")
    class Listing {

        @Test
        void studentSearchByNameCodeOrPhone() throws Exception {
            createStudent("Nguyễn An", "0912345678");
            createStudent("Trần Bình", "0987654321");
            send(get("/admin/students?q=bình"), adminToken, null)
                    .andExpect(jsonPath("$.result.totalElements").value(1))
                    .andExpect(jsonPath("$.result.items[0].code").value("HS00002"));
            send(get("/admin/students?q=hs00001"), adminToken, null)
                    .andExpect(jsonPath("$.result.items[0].fullName").value("Nguyễn An"));
            send(get("/admin/students").param("q", "0912 345"), adminToken, null)
                    .andExpect(jsonPath("$.result.totalElements").value(1));
        }

        /** Not in the spec: a student's level, to offer only that level's students when enrolling (2026-12-13). */
        @Test
        void studentLevelIsOptionalFiltersTheListAndKeepsTheLevelInUse() throws Exception {
            String prep10 = id(send(post("/admin/levels"), adminToken, Map.of("name", "Luyện thi vào 10")));
            Map<String, Object> an = new HashMap<>(studentBody("Nguyễn An", null));
            an.put("levelId", grade9);
            JsonNode created = result(send(post("/admin/students"), adminToken, an).andExpect(status().isOk()));
            assertThat(created.at("/level/name").asText()).isEqualTo("Lớp 9");
            String binh = createStudent("Trần Bình");
            assertThat(result(send(get("/admin/students/" + binh), adminToken, null)).at("/level/id").isMissingNode())
                    .isTrue();

            send(get("/admin/students?levelId=" + grade9), adminToken, null)
                    .andExpect(jsonPath("$.result.totalElements").value(1))
                    .andExpect(jsonPath("$.result.items[0].fullName").value("Nguyễn An"));
            send(get("/admin/students?levelId=" + prep10), adminToken, null)
                    .andExpect(jsonPath("$.result.totalElements").value(0));
            send(get("/admin/students"), adminToken, null).andExpect(jsonPath("$.result.totalElements").value(2));

            // A level a student uses can't be deleted; an unknown level is refused; null clears it.
            send(delete("/admin/levels/" + grade9), adminToken, null).andExpect(jsonPath("$.code").value(1029));
            Map<String, Object> unknown = new HashMap<>(studentBody("Trần Bình", null));
            unknown.put("levelId", "no-such-level");
            send(put("/admin/students/" + binh), adminToken, unknown).andExpect(jsonPath("$.code").value(1022));
            send(put("/admin/students/" + created.at("/id").asText()), adminToken, studentBody("Nguyễn An", null))
                    .andExpect(jsonPath("$.result.level").isEmpty());
            send(delete("/admin/levels/" + grade9), adminToken, null).andExpect(jsonPath("$.code").value(1000));
        }

        /** Not in the spec: schools come from an Admin catalog, and the list filters by school and birth year. */
        @Test
        void schoolsComeFromTheCatalogAndTheListFiltersBySchoolAndBirthYear() throws Exception {
            String tayThanh = id(send(post("/admin/schools"), adminToken, Map.of("name", "THPT Tây Thạnh")));
            send(post("/admin/schools"), adminToken, Map.of("name", "thpt tây thạnh")).andExpect(jsonPath("$.code").value(1028));

            Map<String, Object> an = new HashMap<>(studentBody("Nguyễn An", null));
            an.put("dob", "2011-05-02");
            JsonNode created = result(send(post("/admin/students"), adminToken, an).andExpect(status().isOk()));
            assertThat(created.at("/schoolId").asText()).isEqualTo(leLoiSchool);
            assertThat(created.at("/school").asText()).isEqualTo("THCS Lê Lợi");
            Map<String, Object> son = new HashMap<>(studentBody("Phạm Sơn", null));
            son.put("schoolId", tayThanh);
            son.put("dob", "2008-10-03");
            send(post("/admin/students"), adminToken, son).andExpect(status().isOk());
            createStudent("Trần Bình"); // no date of birth

            send(get("/admin/students?schoolId=" + tayThanh), adminToken, null)
                    .andExpect(jsonPath("$.result.totalElements").value(1))
                    .andExpect(jsonPath("$.result.items[0].fullName").value("Phạm Sơn"));
            send(get("/admin/students?birthYear=2011"), adminToken, null)
                    .andExpect(jsonPath("$.result.totalElements").value(1))
                    .andExpect(jsonPath("$.result.items[0].fullName").value("Nguyễn An"));
            send(get("/admin/students?birthYear=2011&schoolId=" + tayThanh), adminToken, null)
                    .andExpect(jsonPath("$.result.totalElements").value(0));

            // A school is required and must exist; renaming shows everywhere; a school in use can't be deleted.
            Map<String, Object> noSchool = new HashMap<>(studentBody("Lê Chi", null));
            noSchool.remove("schoolId");
            send(post("/admin/students"), adminToken, noSchool).andExpect(jsonPath("$.code").value(1020));
            noSchool.put("schoolId", "no-such-school");
            send(post("/admin/students"), adminToken, noSchool).andExpect(jsonPath("$.code").value(1095));
            send(put("/admin/schools/" + leLoiSchool), adminToken, Map.of("name", "THCS Lê Lợi (Q.3)"))
                    .andExpect(status().isOk());
            send(get("/admin/students/" + created.at("/id").asText()), adminToken, null)
                    .andExpect(jsonPath("$.result.school").value("THCS Lê Lợi (Q.3)"));
            send(delete("/admin/schools/" + tayThanh), adminToken, null).andExpect(jsonPath("$.code").value(1029));
        }

        /** Not in the spec: a subject has a school stage (THCS/THPT); a name is unique within its stage. */
        @Test
        void subjectNamesAreUniquePerGrade() throws Exception {
            JsonNode thcs = result(send(post("/admin/subjects"), adminToken, Map.of("name", "Ngữ văn", "grade", "THCS"))
                    .andExpect(status().isOk()));
            assertThat(thcs.at("/grade").asText()).isEqualTo("THCS");
            String thpt = id(send(post("/admin/subjects"), adminToken, Map.of("name", "ngữ văn", "grade", "THPT")));
            send(post("/admin/subjects"), adminToken, Map.of("name", "NGỮ VĂN", "grade", "THCS"))
                    .andExpect(jsonPath("$.code").value(1028));
            send(put("/admin/subjects/" + thpt), adminToken, Map.of("name", "Ngữ văn", "grade", "THCS"))
                    .andExpect(jsonPath("$.code").value(1028));
            send(put("/admin/subjects/" + thpt), adminToken, Map.of("name", "Ngữ văn"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.result.grade").doesNotExist());
            send(post("/admin/subjects"), adminToken, Map.of("name", "Ngữ văn")).andExpect(jsonPath("$.code").value(1028));
            send(post("/admin/subjects"), adminToken, Map.of("name", "Sử", "grade", "ĐH"))
                    .andExpect(status().isBadRequest());
        }

        /** Not in the spec: a level's school stage limits which subjects its classes take. */
        @Test
        void aClassTakesOnlySubjectsOfItsLevelsStage() throws Exception {
            send(put("/admin/levels/" + grade9), adminToken, Map.of("name", "Lớp 9", "grade", "THCS"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.result.grade").value("THCS"));
            String physics = id(send(post("/admin/subjects"), adminToken, Map.of("name", "Vật lý", "grade", "THPT")));
            String teacher = createTeacher("0901000001", physics).id;
            send(post("/admin/classes"), adminToken,
                    classBody("Lý 9A", physics, teacher, room1, 20, slots(MON_WED_FRI, "18:00", "19:30")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value(1096));
            // A subject without a stage fits any level.
            String mathTeacher = createTeacher("0901000002", math).id;
            createClass("Toán 9A", math, mathTeacher, room1, 20, slots(MON_WED_FRI, "18:00", "19:30"));
        }

        /** Enrolling lists students whose level is in the class level's school stage (levelGrade filter). */
        @Test
        void studentListFiltersByTheLevelsSchoolStage() throws Exception {
            send(put("/admin/levels/" + grade9), adminToken, Map.of("name", "Lớp 9", "grade", "THCS")).andExpect(status().isOk());
            String grade12 = id(send(post("/admin/levels"), adminToken, Map.of("name", "Lớp 12", "grade", "THPT")));
            String university = id(send(post("/admin/levels"), adminToken, Map.of("name", "Đại học", "grade", "THPT")));
            for (String[] s : new String[][]{{"An", grade9}, {"Bình", grade12}, {"Chi", university}}) {
                Map<String, Object> body = new HashMap<>(studentBody(s[0], null));
                body.put("levelId", s[1]);
                send(post("/admin/students"), adminToken, body).andExpect(status().isOk());
            }
            createStudent("Dũng"); // no level: in neither stage

            send(get("/admin/students?levelGrade=THPT"), adminToken, null)
                    .andExpect(jsonPath("$.result.totalElements").value(2))
                    .andExpect(jsonPath("$.result.items[0].fullName").value("Bình"))
                    .andExpect(jsonPath("$.result.items[1].fullName").value("Chi"));
            send(get("/admin/students?levelGrade=THCS"), adminToken, null)
                    .andExpect(jsonPath("$.result.totalElements").value(1));
        }

        /** The dev demo data (app.demo-data.enabled, off in tests) only adds what is missing, so a second run adds nothing. */
        @Test
        void demoDataFillsTheCatalogsAndGradesOnceOnly() throws Exception {
            DemoDataSeeder seeder = new DemoDataSeeder();
            beanFactory.autowireBean(seeder);
            TransactionTemplate tx = new TransactionTemplate(transactionManager);
            tx.executeWithoutResult(status -> seeder.run(null));

            long students = studentRepository.count();
            assertThat(students).isBetween(70L, 119L);
            assertThat(levelRepository.count()).isEqualTo(9); // the existing "Lớp 9" is reused
            assertThat(levelRepository.findById(grade9).orElseThrow().getGrade()).isEqualTo(SubjectGrade.THCS);
            assertThat(subjectRepository.findAll()).filteredOn(s -> s.getGrade() == SubjectGrade.THPT).hasSize(15);
            assertThat(schoolRepository.count()).isEqualTo(2);
            JsonNode stats = result(send(get("/admin/dashboard/students-by-grade"), adminToken, null));
            stats.at("/grades").forEach(g -> assertThat(g.at("/count").asLong()).isBetween(10L, 17L));
            send(get("/admin/students?levelGrade=THPT&size=1"), adminToken, null)
                    .andExpect(jsonPath("$.result.totalElements").value(stats.at("/grades/4/count").asLong()
                            + stats.at("/grades/5/count").asLong() + stats.at("/grades/6/count").asLong()));

            // Teachers and classes: no clash, each new class has students of its level and upcoming sessions.
            assertThat(teacherRepository.count()).isEqualTo(8);
            assertThat(classRepository.count()).isEqualTo(16);
            long enrollments = enrollmentRepository.count();
            assertThat(enrollments).isGreaterThan(80);
            tx.executeWithoutResult(status -> assertThat(enrollmentRepository.findAll())
                    .allMatch(e -> e.getStudent().getLevel().getId().equals(e.getClazz().getLevel().getId())));
            assertThat(sessionRepository.count()).isPositive();
            String teacherToken = loginToken("0903000001", "Teacher@123");
            send(get("/teacher/classes"), teacherToken, null)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.result.length()").value(3));

            tx.executeWithoutResult(status -> seeder.run(null));
            assertThat(studentRepository.count()).isEqualTo(students);
            assertThat(levelRepository.count()).isEqualTo(9);
            assertThat(subjectRepository.count()).isEqualTo(27);
            assertThat(teacherRepository.count()).isEqualTo(8);
            assertThat(classRepository.count()).isEqualTo(16);
            assertThat(enrollmentRepository.count()).isEqualTo(enrollments);
        }

        /** Levels come back with numbers in number order, so "Lớp 6" is before "Lớp 10". */
        @Test
        void levelsAreSortedByTheirNumbers() throws Exception {
            for (String name : List.of("Lớp 10", "Lớp 6", "Lớp 12", "Đại học")) {
                send(post("/admin/levels"), adminToken, Map.of("name", name)).andExpect(status().isOk());
            }
            List<String> names = new ArrayList<>();
            result(send(get("/admin/levels"), adminToken, null)).forEach(l -> names.add(l.at("/name").asText()));
            assertThat(names.stream().filter(n -> n.startsWith("Lớp ")).toList())
                    .containsSubsequence("Lớp 6", "Lớp 10", "Lớp 12");
        }

        /** Not in the spec: the Admin overview counts active students by school grade 6–12. */
        @Test
        void dashboardCountsActiveStudentsByGrade() throws Exception {
            for (String grade : List.of("6", "Lớp 6", "10A1", "12", "", "Đại học")) {
                Map<String, Object> body = new HashMap<>(studentBody("HS " + grade, null));
                body.put("schoolGrade", grade);
                send(post("/admin/students"), adminToken, body).andExpect(status().isOk());
            }
            String left = createStudent("Đã nghỉ"); // grade 9, then inactive: not counted
            send(put("/admin/students/" + left), adminToken, studentBody("Đã nghỉ", "INACTIVE")).andExpect(status().isOk());

            JsonNode stats = result(send(get("/admin/dashboard/students-by-grade"), adminToken, null));
            assertThat(stats.at("/total").asLong()).isEqualTo(6);
            assertThat(stats.at("/other").asLong()).isEqualTo(2);
            assertThat(stats.at("/grades")).hasSize(7);
            assertThat(stats.at("/grades/0/grade").asInt()).isEqualTo(6);
            assertThat(stats.at("/grades/0/count").asLong()).isEqualTo(2);
            assertThat(stats.at("/grades/3/count").asLong()).isZero(); // grade 9
            assertThat(stats.at("/grades/4/count").asLong()).isEqualTo(1); // grade 10
            assertThat(stats.at("/grades/6/count").asLong()).isEqualTo(1); // grade 12
        }

        @Test
        void timetableByRoomAndTeacher() throws Exception {
            String teacherA = createTeacher("0901000001", math).id;
            String teacherB = createTeacher("0901000002", math).id;
            createClass("Toán 9A", math, teacherA, room1, 20, slots(MON_WED_FRI, "18:00", "19:30"));
            createClass("Toán 9B", math, teacherB, room2, 20, slots(List.of(3), "18:00", "19:30"));
            assertThat(result(send(get("/admin/timetable"), adminToken, null))).hasSize(4);
            assertThat(result(send(get("/admin/timetable?roomId=" + room1), adminToken, null))).hasSize(3);
            assertThat(result(send(get("/admin/timetable?teacherId=" + teacherB), adminToken, null))).hasSize(1);
        }

        @Test
        void usedCatalogRowsCantBeDeleted() throws Exception {
            String teacher = createTeacher("0901000001", math).id;
            createClass("Toán 9A", math, teacher, room1, 20, slots(MON_WED_FRI, "18:00", "19:30"));
            send(delete("/admin/subjects/" + math), adminToken, null).andExpect(jsonPath("$.code").value(1029));
            send(delete("/admin/rooms/" + room1), adminToken, null).andExpect(jsonPath("$.code").value(1029));
            send(delete("/admin/levels/" + grade9), adminToken, null).andExpect(jsonPath("$.code").value(1029));
            send(put("/admin/rooms/" + room1), adminToken, Map.of("name", "P101", "capacity", 10))
                    .andExpect(jsonPath("$.code").value(1048));
            send(post("/admin/subjects"), adminToken, Map.of("name", "toán")).andExpect(jsonPath("$.code").value(1028));
        }
    }

    // ---------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("Teaching registrations (beyond the spec, 2026-12-18): teachers register their hours, classes open from them")
    class TeachingRegistrations {

        private Map<String, Object> registration(String subject, List<Integer> weekdays, String start, String end,
                                                 String from, String to) {
            Map<String, Object> body = new HashMap<>();
            body.put("levelId", grade9);
            body.put("subjectId", subject);
            body.put("startTime", start);
            body.put("endTime", end);
            body.put("weekdays", weekdays);
            body.put("startDate", from);
            body.put("endDate", to);
            return body;
        }

        @Test
        void aTeacherRegistersTheirOwnHoursUpToThreeMonthsAhead() throws Exception {
            NewTeacher teacher = createTeacher("0901000001", math);
            NewTeacher other = createTeacher("0901000002", math);
            String token = teacherToken(teacher.username);

            // Today is 12/12/2026: the end date may be 12/03/2027 at the latest.
            JsonNode created = result(send(post("/teacher/registrations"), token,
                    registration(math, List.of(6, 2, 4), "17:30", "19:00", "2026-12-14", "2027-03-12"))
                    .andExpect(status().isOk()));
            assertThat(created.at("/teacherId").asText()).isEqualTo(teacher.id);
            assertThat(created.at("/weekdays").toString()).isEqualTo("[2,4,6]");
            assertThat(created.at("/status").asText()).isEqualTo("OPEN");
            send(post("/teacher/registrations"), token,
                    registration(math, List.of(3), "17:30", "19:00", "2026-12-14", "2027-03-13"))
                    .andExpect(jsonPath("$.code").value(1100));
            send(post("/teacher/registrations"), token,
                    registration(math, List.of(3), "17:30", "19:00", "2026-12-11", "2027-01-31"))
                    .andExpect(jsonPath("$.code").value(1101));
            // A subject the teacher doesn't teach; a subject of the other school stage.
            send(post("/teacher/registrations"), token,
                    registration(physics, List.of(3), "17:30", "19:00", "2026-12-14", "2027-01-31"))
                    .andExpect(jsonPath("$.code").value(1041));
            // Overlapping their own registration on Monday is refused; Tuesday at that time is fine.
            send(post("/teacher/registrations"), token,
                    registration(math, List.of(2), "18:30", "20:00", "2027-01-01", "2027-02-28"))
                    .andExpect(jsonPath("$.code").value(1102))
                    .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("T2 17:30–19:00")));
            send(post("/teacher/registrations"), token,
                    registration(math, List.of(3), "18:30", "20:00", "2027-01-01", "2027-02-28"))
                    .andExpect(status().isOk());

            // A teacher sees and changes only their own; the Admin sees everyone's and can register for a teacher.
            String otherToken = teacherToken(other.username);
            assertThat(result(send(get("/teacher/registrations"), otherToken, null))).isEmpty();
            send(delete("/teacher/registrations/" + created.at("/id").asText()), otherToken, null)
                    .andExpect(jsonPath("$.code").value(1098));
            Map<String, Object> forOther = registration(math, List.of(7), "08:00", "09:30", "2026-12-19", "2027-02-27");
            forOther.put("teacherId", other.id);
            send(post("/admin/registrations"), adminToken, forOther).andExpect(status().isOk());
            assertThat(result(send(get("/admin/registrations"), adminToken, null))).hasSize(3);
            assertThat(result(send(get("/admin/registrations?teacherId=" + other.id), adminToken, null))).hasSize(1);
            send(get("/admin/registrations"), token, null).andExpect(status().isForbidden());
        }

        @Test
        void aClassOpensFromOneRegistrationAndTakesItsHours() throws Exception {
            NewTeacher teacher = createTeacher("0901000001", math);
            String token = teacherToken(teacher.username);
            String registrationId = result(send(post("/teacher/registrations"), token,
                    registration(math, List.of(2, 4), "17:30", "19:00", "2026-12-14", "2027-02-28"))).at("/id").asText();

            JsonNode clazz = result(send(post("/admin/classes"), adminToken, Map.of("name", "Toán 9 – Ca chiều",
                    "registrationId", registrationId, "roomId", room1, "maxStudents", 20)).andExpect(status().isOk()));
            assertThat(clazz.at("/teacher/id").asText()).isEqualTo(teacher.id);
            assertThat(clazz.at("/subject/id").asText()).isEqualTo(math);
            assertThat(clazz.at("/startDate").asText()).isEqualTo("2026-12-14");
            assertThat(clazz.at("/endDate").asText()).isEqualTo("2027-02-28");
            assertThat(clazz.at("/schedules")).hasSize(2);
            assertThat(clazz.at("/schedules/1/weekday").asInt()).isEqualTo(4);
            assertThat(clazz.at("/schedules/1/startTime").asText()).startsWith("17:30");

            // Used once: no second class, and the teacher can no longer change or delete it.
            JsonNode mine = result(send(get("/teacher/registrations"), token, null));
            assertThat(mine.at("/0/status").asText()).isEqualTo("USED");
            assertThat(mine.at("/0/className").asText()).isEqualTo("Toán 9 – Ca chiều");
            send(post("/admin/classes"), adminToken, Map.of("name", "Toán 9 – lần 2",
                    "registrationId", registrationId, "roomId", room2, "maxStudents", 20))
                    .andExpect(jsonPath("$.code").value(1099));
            send(delete("/teacher/registrations/" + registrationId), token, null)
                    .andExpect(jsonPath("$.code").value(1099));

            // A registration whose dates have passed can't open a class.
            String late = result(send(post("/teacher/registrations"), token,
                    registration(math, List.of(6), "17:30", "19:00", "2026-12-18", "2026-12-31"))).at("/id").asText();
            clock.setInstant(java.time.Instant.parse("2027-01-02T02:00:00Z"));
            assertThat(result(send(get("/teacher/registrations?status=EXPIRED"), token, null))).hasSize(1);
            send(post("/admin/classes"), adminToken, Map.of("name", "Toán 9 – muộn",
                    "registrationId", late, "roomId", room2, "maxStudents", 20))
                    .andExpect(jsonPath("$.code").value(1103));
        }
    }

        // ----- helpers -----

    record NewTeacher(String id, String userId, String username) {
    }

    private NewTeacher createTeacher(String phone, String subjectId) throws Exception {
        JsonNode created = result(send(post("/admin/teachers"), adminToken,
                Map.of("fullName", "GV " + phone, "phone", phone, "type", "PART_TIME", "subjectIds", List.of(subjectId)))
                .andExpect(status().isOk()));
        assertThat(created.at("/temporaryPassword").asText()).isNotBlank();
        return new NewTeacher(created.at("/teacher/id").asText(), created.at("/teacher/userId").asText(),
                created.at("/teacher/username").asText());
    }

    private String createClass(String name, String subject, String teacher, String room, int max,
                               List<Map<String, Object>> slots) throws Exception {
        return result(send(post("/admin/classes"), adminToken, classBody(name, subject, teacher, room, max, slots))
                .andExpect(status().isOk())).at("/id").asText();
    }

    private Map<String, Object> classBody(String name, String subject, String teacher, String room, int max,
                                          List<Map<String, Object>> slots) {
        return classBody(name, subject, teacher, room, max, slots, START, END);
    }

    private Map<String, Object> classBody(String name, String subject, String teacher, String room, int max,
                                          List<Map<String, Object>> slots, String start, String end) {
        Map<String, Object> body = new HashMap<>();
        body.put("name", name);
        body.put("subjectId", subject);
        body.put("levelId", grade9);
        body.put("teacherId", teacher);
        body.put("roomId", room);
        body.put("startDate", start);
        body.put("endDate", end);
        body.put("maxStudents", max);
        body.put("schedules", slots);
        return body;
    }

    private static List<Map<String, Object>> slots(List<Integer> weekdays, String start, String end) {
        return weekdays.stream()
                .map(day -> Map.<String, Object>of("weekday", day, "startTime", start, "endTime", end))
                .toList();
    }

    private String createStudent(String name) throws Exception {
        return createStudent(name, null);
    }

    private String createStudent(String name, String parentPhone) throws Exception {
        Map<String, Object> body = new HashMap<>(studentBody(name, null));
        if (parentPhone != null) {
            body.put("parentPhone", parentPhone.replace(" ", ""));
        }
        return id(send(post("/admin/students"), adminToken, body));
    }

    private Map<String, Object> studentBody(String name, String status) {
        Map<String, Object> body = new HashMap<>();
        body.put("fullName", name);
        body.put("schoolId", leLoiSchool);
        body.put("schoolGrade", "9");
        body.put("parentName", "PH " + name);
        body.put("note", "ghi chú nội bộ");
        if (status != null) {
            body.put("status", status);
        }
        return body;
    }

    private String enroll(String student, String clazz) throws Exception {
        return result(send(post("/admin/enrollments"), adminToken, Map.of("studentId", student, "classId", clazz))
                .andExpect(status().isOk())).at("/id").asText();
    }

    /** Gives the account a known password and skips the forced change, then logs in. */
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

    private ResultActions login(String username, String password) throws Exception {
        return send(post("/auth/login"), null, Map.of("username", username, "password", password));
    }

    private String loginToken(String username, String password) throws Exception {
        return result(login(username, password).andExpect(status().isOk())).at("/token").asText();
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

    private JsonNode json(String value) throws Exception {
        return objectMapper.readTree(value);
    }
}
