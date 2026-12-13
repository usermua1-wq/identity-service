package com.devteria.identity_service.configuration;

import com.devteria.identity_service.entity.ClassSchedule;
import com.devteria.identity_service.entity.Clazz;
import com.devteria.identity_service.entity.Enrollment;
import com.devteria.identity_service.entity.Level;
import com.devteria.identity_service.entity.Room;
import com.devteria.identity_service.entity.School;
import com.devteria.identity_service.entity.Student;
import com.devteria.identity_service.entity.Subject;
import com.devteria.identity_service.entity.Teacher;
import com.devteria.identity_service.entity.User;
import com.devteria.identity_service.enums.EnrollmentStatus;
import com.devteria.identity_service.enums.Role;
import com.devteria.identity_service.enums.StudentStatus;
import com.devteria.identity_service.enums.SubjectGrade;
import com.devteria.identity_service.enums.TeacherStatus;
import com.devteria.identity_service.enums.TeacherType;
import com.devteria.identity_service.enums.UserStatus;
import com.devteria.identity_service.exception.AppException;
import com.devteria.identity_service.repository.ClassRepository;
import com.devteria.identity_service.repository.EnrollmentRepository;
import com.devteria.identity_service.repository.LevelRepository;
import com.devteria.identity_service.repository.RoomRepository;
import com.devteria.identity_service.repository.SchoolRepository;
import com.devteria.identity_service.repository.StudentRepository;
import com.devteria.identity_service.repository.SubjectRepository;
import com.devteria.identity_service.repository.TeacherRepository;
import com.devteria.identity_service.repository.UserRepository;
import com.devteria.identity_service.service.DashboardService;
import com.devteria.identity_service.service.ScheduleRules;
import com.devteria.identity_service.service.Schedules.Slot;
import com.devteria.identity_service.service.SessionGenerator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;

/**
 * Demo data for a development machine (asked for by the user on 2026-12-13), loaded at startup when
 * {@code app.demo-data.enabled} is true. It only adds what is missing, so it is safe on every start and never
 * changes rows someone already edited, except to fill an empty school stage:
 * <ul>
 *   <li>schools THCS Lê Lợi and THPT Tây Thạnh;</li>
 *   <li>levels Lớp 6–12, Luyện thi vào 10 and Đại học with their school stage (THCS/THPT);</li>
 *   <li>the THCS and THPT subject lists (a subject of the same name without a stage gets the stage);</li>
 *   <li>active students for school grades 6–12 until each grade has at least 10 (10–17 per grade when empty);</li>
 *   <li>rooms P201–P206, eight teachers (username = phone 090300000N, password {@value #TEACHER_PASSWORD}, no forced
 *       change) and sixteen classes over this month and the next eight, with their sessions. A class is created only
 *       if no class has its name and its teacher and room are free (BR-04); a new class then takes up to
 *       {@value #STUDENTS_PER_CLASS} active students of its level who aren't busy at that time and were in no class
 *       before.</li>
 * </ul>
 * Rows are written directly, without audit entries, as a system load. Runs after the other startup fixes.
 */
@Slf4j
@Component
@Order(Ordered.LOWEST_PRECEDENCE)
@ConditionalOnProperty(prefix = "app.demo-data", name = "enabled", havingValue = "true")
public class DemoDataSeeder implements ApplicationRunner {
    static final String THCS_SCHOOL = "THCS Lê Lợi";
    static final String THPT_SCHOOL = "THPT Tây Thạnh";

    static final Map<String, SubjectGrade> LEVELS = new LinkedHashMap<>();

    static {
        for (int g = 6; g <= 12; g++) LEVELS.put("Lớp " + g, g <= 9 ? SubjectGrade.THCS : SubjectGrade.THPT);
        LEVELS.put("Luyện thi vào 10", SubjectGrade.THCS);
        LEVELS.put("Đại học", SubjectGrade.THPT);
    }

    static final List<String> THCS_SUBJECTS = List.of("Ngữ văn", "Toán", "Ngoại ngữ", "Giáo dục công dân", "Lịch sử",
            "Địa lí", "Khoa học tự nhiên", "Công nghệ", "Tin học", "Giáo dục thể chất", "Âm nhạc", "Mĩ thuật");
    static final List<String> THPT_SUBJECTS = List.of("Ngữ văn", "Toán học", "Ngoại ngữ 1", "Giáo dục thể chất",
            "Giáo dục quốc phòng và an ninh", "Giáo dục kinh tế và pháp luật", "Vật lý", "Hóa học", "Sinh học",
            "Lịch sử", "Địa lý", "Giáo dục công dân", "Tin học", "Công nghệ", "Ngoại ngữ 2");

    private static final String[] HO = {"Nguyễn", "Trần", "Lê", "Phạm", "Hoàng", "Huỳnh", "Phan", "Vũ", "Võ", "Đặng",
            "Bùi", "Đỗ", "Hồ", "Ngô", "Dương", "Lý"};
    private static final String[] DEM = {"Văn", "Thị", "Minh", "Ngọc", "Gia", "Thanh", "Hoàng", "Quốc", "Bảo", "Khánh",
            "Anh", "Đức", "Thu", "Hải"};
    private static final String[] TEN = {"An", "Bình", "Châu", "Dũng", "Giang", "Hà", "Hân", "Hiếu", "Huy", "Khang",
            "Khoa", "Linh", "Long", "Mai", "My", "Nam", "Nhi", "Phát", "Phúc", "Quân", "Quỳnh", "Sơn", "Tâm", "Thảo",
            "Trang", "Trí", "Tú", "Uyên", "Vy", "Yến"};
    static final String TEACHER_PASSWORD = "Teacher@123";
    static final int STUDENTS_PER_CLASS = 10;

    /** A demo teacher: phone (also the username), name, subjects as "name/STAGE". */
    record DemoTeacher(String phone, String name, List<String> subjects) {
    }

    static final List<DemoTeacher> TEACHERS = List.of(
            new DemoTeacher("0903000001", "Phạm Minh Tuấn", List.of("Toán/THCS", "Toán học/THPT")),
            new DemoTeacher("0903000002", "Nguyễn Thu Hà", List.of("Ngữ văn/THCS", "Ngữ văn/THPT")),
            new DemoTeacher("0903000003", "Lê Quang Huy", List.of("Ngoại ngữ/THCS", "Ngoại ngữ 1/THPT")),
            new DemoTeacher("0903000004", "Trần Đức Long", List.of("Khoa học tự nhiên/THCS", "Vật lý/THPT")),
            new DemoTeacher("0903000005", "Võ Thị Mai", List.of("Hóa học/THPT", "Sinh học/THPT")),
            new DemoTeacher("0903000006", "Đặng Hải Nam", List.of("Tin học/THCS", "Tin học/THPT")),
            new DemoTeacher("0903000007", "Bùi Ngọc Lan", List.of("Lịch sử/THCS", "Địa lí/THCS", "Lịch sử/THPT", "Địa lý/THPT")),
            new DemoTeacher("0903000008", "Hoàng Gia Bảo", List.of("Toán/THCS", "Toán học/THPT")));

    /** Mon–Wed–Fri or Tue–Thu–Sat; afternoon 17:30–19:00 or evening 19:15–20:45. */
    static final List<Integer> MWF = List.of(2, 4, 6);
    static final List<Integer> TTS = List.of(3, 5, 7);
    static final LocalTime[] AFTERNOON = {LocalTime.of(17, 30), LocalTime.of(19, 0)};
    static final LocalTime[] EVENING = {LocalTime.of(19, 15), LocalTime.of(20, 45)};

    record DemoClass(String name, String subject, String level, String teacherPhone, String room,
                     List<Integer> days, LocalTime[] time) {
    }

    /** No teacher or room is used twice at the same days and time. */
    static final List<DemoClass> CLASSES = List.of(
            new DemoClass("Toán 6A – Ca chiều", "Toán/THCS", "Lớp 6", "0903000001", "P201", MWF, AFTERNOON),
            new DemoClass("Toán 7A – Ca tối", "Toán/THCS", "Lớp 7", "0903000001", "P201", MWF, EVENING),
            new DemoClass("Toán 8A – Ca chiều", "Toán/THCS", "Lớp 8", "0903000008", "P202", MWF, AFTERNOON),
            new DemoClass("Toán 9 – Luyện thi vào 10", "Toán/THCS", "Luyện thi vào 10", "0903000008", "P202", TTS, EVENING),
            new DemoClass("Văn 9A – Ca chiều", "Ngữ văn/THCS", "Lớp 9", "0903000002", "P203", MWF, AFTERNOON),
            new DemoClass("Văn 12 – Ca tối", "Ngữ văn/THPT", "Lớp 12", "0903000002", "P203", TTS, EVENING),
            new DemoClass("Anh 8A – Ca tối", "Ngoại ngữ/THCS", "Lớp 8", "0903000003", "P204", MWF, EVENING),
            new DemoClass("Anh 11 – Ca chiều", "Ngoại ngữ 1/THPT", "Lớp 11", "0903000003", "P204", TTS, AFTERNOON),
            new DemoClass("Toán 10A – Ca tối", "Toán học/THPT", "Lớp 10", "0903000001", "P201", TTS, EVENING),
            new DemoClass("Toán 12 – Ca chiều", "Toán học/THPT", "Lớp 12", "0903000008", "P202", TTS, AFTERNOON),
            new DemoClass("Lý 10 – Ca tối", "Vật lý/THPT", "Lớp 10", "0903000004", "P205", MWF, EVENING),
            new DemoClass("KHTN 7 – Ca chiều", "Khoa học tự nhiên/THCS", "Lớp 7", "0903000004", "P205", TTS, AFTERNOON),
            new DemoClass("Hóa 11 – Ca tối", "Hóa học/THPT", "Lớp 11", "0903000005", "P206", MWF, EVENING),
            new DemoClass("Sinh 12 – Ca chiều", "Sinh học/THPT", "Lớp 12", "0903000005", "P206", MWF, AFTERNOON),
            new DemoClass("Tin 10 – Ca chiều", "Tin học/THPT", "Lớp 10", "0903000006", "P205", MWF, AFTERNOON),
            new DemoClass("Toán ĐH – Ca tối", "Toán học/THPT", "Đại học", "0903000008", "P202", MWF, EVENING));

    private static final int MIN_PER_GRADE = 10;
    private static final int MAX_PER_GRADE = 17;

    @Autowired
    SchoolRepository schoolRepository;

    @Autowired
    LevelRepository levelRepository;

    @Autowired
    SubjectRepository subjectRepository;

    @Autowired
    StudentRepository studentRepository;

    @Autowired
    Clock clock;

    @Autowired
    RoomRepository roomRepository;

    @Autowired
    UserRepository userRepository;

    @Autowired
    TeacherRepository teacherRepository;

    @Autowired
    ClassRepository classRepository;

    @Autowired
    EnrollmentRepository enrollmentRepository;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Autowired
    ScheduleRules scheduleRules;

    @Autowired
    SessionGenerator sessionGenerator;

    /** Fixed seed: every machine gets the same names. */
    private final Random random = new Random(20261213L);

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        School thcs = school(THCS_SCHOOL);
        School thpt = school(THPT_SCHOOL);
        Map<String, Level> levels = levels();
        int subjects = subjects();
        int students = students(levels, thcs, thpt);
        Map<String, Room> rooms = rooms();
        Map<String, Teacher> teachers = teachers();
        int[] classes = classes(levels, rooms, teachers);
        log.info("Demo data: {} subjects, {} students, {} teachers, {} classes, {} enrollments added (app.demo-data.enabled)",
                subjects, students, teachers.size(), classes[0], classes[1]);
    }

    private School school(String name) {
        return schoolRepository.findFirstByNameIgnoreCase(name)
                .orElseGet(() -> schoolRepository.save(School.builder().name(name).build()));
    }

    private Map<String, Level> levels() {
        Map<String, Level> byName = new HashMap<>();
        for (Level level : levelRepository.findAll()) byName.put(level.getName().trim().toLowerCase(), level);
        Map<String, Level> result = new HashMap<>();
        LEVELS.forEach((name, grade) -> {
            Level level = byName.get(name.toLowerCase());
            if (level == null) {
                level = levelRepository.save(Level.builder().name(name).grade(grade).build());
            } else if (level.getGrade() == null) {
                level.setGrade(grade);
                levelRepository.save(level);
            }
            result.put(name, level);
        });
        return result;
    }

    private int subjects() {
        List<Subject> all = new ArrayList<>(subjectRepository.findAll());
        int added = 0;
        for (SubjectGrade grade : SubjectGrade.values()) {
            for (String name : grade == SubjectGrade.THCS ? THCS_SUBJECTS : THPT_SUBJECTS) {
                if (all.stream().anyMatch(s -> s.getName().equalsIgnoreCase(name) && s.getGrade() == grade)) continue;
                Optional<Subject> ungraded = all.stream()
                        .filter(s -> s.getName().equalsIgnoreCase(name) && s.getGrade() == null).findFirst();
                if (ungraded.isPresent()) {
                    ungraded.get().setGrade(grade);
                    subjectRepository.save(ungraded.get());
                } else {
                    all.add(subjectRepository.save(Subject.builder().name(name).grade(grade).build()));
                    added++;
                }
            }
        }
        return added;
    }

    private int students(Map<String, Level> levels, School thcs, School thpt) {
        long[] perGrade = new long[13];
        for (Object[] row : studentRepository.countBySchoolGrade(StudentStatus.ACTIVE)) {
            Integer grade = DashboardService.gradeOf((String) row[0]);
            if (grade != null) perGrade[grade] += ((Number) row[1]).longValue();
        }
        int next = nextCodeNumber();
        int added = 0;
        int year = LocalDate.now(clock).getYear();
        for (int grade = 6; grade <= 12; grade++) {
            if (perGrade[grade] >= MIN_PER_GRADE) continue;
            long target = MIN_PER_GRADE + random.nextInt(MAX_PER_GRADE - MIN_PER_GRADE + 1);
            for (long i = perGrade[grade]; i < target; i++) {
                // A student in grade g is about g + 6 years old.
                LocalDate dob = LocalDate.of(year - grade - 6, 1 + random.nextInt(12), 1 + random.nextInt(28));
                studentRepository.save(Student.builder()
                        .code("HS" + String.format("%05d", next++))
                        .fullName(pick(HO) + " " + pick(DEM) + " " + pick(TEN))
                        .dob(dob)
                        .school(grade <= 9 ? thcs : thpt)
                        .schoolGrade(grade + "A" + (1 + random.nextInt(6)))
                        .level(levels.get("Lớp " + grade))
                        .parentName(pick(HO) + " " + pick(DEM) + " " + pick(TEN))
                        .parentPhone("09" + (10_000_000 + random.nextInt(90_000_000)))
                        .status(StudentStatus.ACTIVE)
                        .build());
                added++;
            }
        }
        return added;
    }

    private Map<String, Room> rooms() {
        Map<String, Room> byName = new HashMap<>();
        for (Room room : roomRepository.findAll()) byName.put(room.getName().toUpperCase(), room);
        Map<String, Room> result = new HashMap<>();
        for (int i = 1; i <= 6; i++) {
            String name = "P20" + i;
            result.put(name, byName.computeIfAbsent(name,
                    n -> roomRepository.save(Room.builder().name(n).capacity(25).build())));
        }
        return result;
    }

    /** The demo teachers that are new in this run, by phone; existing accounts are left alone. */
    private Map<String, Teacher> teachers() {
        Map<String, Teacher> created = new HashMap<>();
        List<Subject> subjects = subjectRepository.findAll();
        for (DemoTeacher demo : TEACHERS) {
            if (userRepository.existsByUsername(demo.phone())) continue;
            User user = userRepository.save(User.builder()
                    .username(demo.phone())
                    .passwordHash(passwordEncoder.encode(TEACHER_PASSWORD))
                    .role(Role.TEACHER)
                    .status(UserStatus.ACTIVE)
                    .fullName(demo.name())
                    .phone(demo.phone())
                    .build());
            Set<Subject> teaches = new HashSet<>();
            for (String key : demo.subjects()) subject(subjects, key).ifPresent(teaches::add);
            created.put(demo.phone(), teacherRepository.save(Teacher.builder()
                    .user(user)
                    .subjects(teaches)
                    .type(TeacherType.PART_TIME)
                    .status(TeacherStatus.ACTIVE)
                    .build()));
        }
        return created;
    }

    private static Optional<Subject> subject(List<Subject> subjects, String key) {
        String[] parts = key.split("/");
        SubjectGrade grade = SubjectGrade.valueOf(parts[1]);
        return subjects.stream().filter(s -> s.getName().equalsIgnoreCase(parts[0]) && s.getGrade() == grade).findFirst();
    }

    /** Returns {classes added, enrollments added}. */
    private int[] classes(Map<String, Level> levels, Map<String, Room> rooms, Map<String, Teacher> newTeachers) {
        Set<String> names = new HashSet<>();
        for (Clazz c : classRepository.findAll()) names.add(c.getName().toLowerCase());
        List<Subject> subjects = subjectRepository.findAll();
        LocalDate today = LocalDate.now(clock);
        LocalDate start = today.withDayOfMonth(1);
        LocalDate end = start.plusMonths(9).minusDays(1);
        // Students already in a class keep their own timetable; the demo leaves them out.
        Set<String> busyBefore = new HashSet<>();
        List<Student> active = studentRepository.findAll().stream()
                .filter(st -> st.getStatus() == StudentStatus.ACTIVE)
                .sorted(Comparator.comparing(Student::getCode))
                .toList();
        for (Student st : active) {
            if (enrollmentRepository.existsByStudentIdAndStatusIn(st.getId(), ScheduleRules.SEATED)) busyBefore.add(st.getId());
        }
        Map<String, Set<String>> busyAt = new HashMap<>(); // student id -> "days@time" slots taken by a demo class
        int classesAdded = 0;
        int enrollmentsAdded = 0;
        for (DemoClass demo : CLASSES) {
            Teacher teacher = newTeachers.get(demo.teacherPhone());
            Optional<Subject> subject = subject(subjects, demo.subject());
            Level level = levels.get(demo.level());
            if (names.contains(demo.name().toLowerCase()) || teacher == null || subject.isEmpty() || level == null) continue;
            List<Slot> slots = demo.days().stream().map(d -> new Slot(d, demo.time()[0], demo.time()[1])).toList();
            Room room = rooms.get(demo.room());
            try {
                scheduleRules.checkTeacherAndRoomFree(null, teacher.getId(), room.getId(), start, end, slots);
            } catch (AppException e) {
                log.warn("Demo data: class {} skipped: {}", demo.name(), e.getMessage());
                continue;
            }
            Clazz clazz = Clazz.builder()
                    .name(demo.name())
                    .subject(subject.get())
                    .level(level)
                    .teacher(teacher)
                    .room(room)
                    .startDate(start)
                    .endDate(end)
                    .maxStudents(20)
                    .build();
            for (Slot slot : slots) {
                clazz.getSchedules().add(ClassSchedule.builder()
                        .clazz(clazz).weekday(slot.weekday()).startTime(slot.start()).endTime(slot.end()).build());
            }
            classRepository.saveAndFlush(clazz);
            names.add(demo.name().toLowerCase());
            classesAdded++;

            String when = demo.days() + "@" + demo.time()[0];
            int taken = 0;
            for (Student st : active) {
                if (taken >= STUDENTS_PER_CLASS) break;
                if (st.getLevel() == null || !st.getLevel().getId().equals(level.getId())) continue;
                if (busyBefore.contains(st.getId())) continue;
                Set<String> busy = busyAt.computeIfAbsent(st.getId(), k -> new HashSet<>());
                if (!busy.add(when)) continue;
                enrollmentRepository.save(Enrollment.builder()
                        .student(st)
                        .clazz(clazz)
                        .joinedAt(start)
                        .status(EnrollmentStatus.ACTIVE)
                        .billableFrom(start)
                        .build());
                taken++;
            }
            enrollmentsAdded += taken;
            enrollmentRepository.flush();
            sessionGenerator.generateAhead(clazz.getId());
        }
        return new int[]{classesAdded, enrollmentsAdded};
    }

    private int nextCodeNumber() {
        String max = studentRepository.findMaxCode();
        if (max == null || !max.startsWith("HS")) return 1;
        try {
            return Integer.parseInt(max.substring(2)) + 1;
        } catch (NumberFormatException e) {
            return (int) studentRepository.count() + 1;
        }
    }

    private String pick(String[] names) {
        return names[random.nextInt(names.length)];
    }
}
