package com.devteria.identity_service.configuration;

import com.devteria.identity_service.entity.Level;
import com.devteria.identity_service.entity.School;
import com.devteria.identity_service.entity.Student;
import com.devteria.identity_service.entity.Subject;
import com.devteria.identity_service.enums.StudentStatus;
import com.devteria.identity_service.enums.SubjectGrade;
import com.devteria.identity_service.repository.LevelRepository;
import com.devteria.identity_service.repository.SchoolRepository;
import com.devteria.identity_service.repository.StudentRepository;
import com.devteria.identity_service.repository.SubjectRepository;
import com.devteria.identity_service.service.DashboardService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.*;

/**
 * Demo data for a development machine (asked for by the user on 2026-12-13), loaded at startup when
 * {@code app.demo-data.enabled} is true. It only adds what is missing, so it is safe on every start and never
 * changes rows someone already edited, except to fill an empty school stage:
 * <ul>
 *   <li>schools THCS Lê Lợi and THPT Tây Thạnh;</li>
 *   <li>levels Lớp 6–12, Luyện thi vào 10 and Đại học with their school stage (THCS/THPT);</li>
 *   <li>the THCS and THPT subject lists (a subject of the same name without a stage gets the stage);</li>
 *   <li>active students for school grades 6–12 until each grade has at least 10 (10–17 per grade when empty).</li>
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
        log.info("Demo data: {} subjects and {} students added (app.demo-data.enabled)", subjects, students);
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
