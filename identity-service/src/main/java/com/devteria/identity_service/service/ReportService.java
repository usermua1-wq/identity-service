package com.devteria.identity_service.service;

import com.devteria.identity_service.dto.response.AttendanceCounts;
import com.devteria.identity_service.dto.response.AttendanceReportDTO;
import com.devteria.identity_service.dto.response.ClassOccupancyReportDTO;
import com.devteria.identity_service.dto.response.StudentFlowReportDTO;
import com.devteria.identity_service.entity.Enrollment;
import com.devteria.identity_service.entity.Student;
import com.devteria.identity_service.enums.EnrollmentStatus;
import com.devteria.identity_service.repository.ClassRepository;
import com.devteria.identity_service.repository.EnrollmentRepository;
import com.devteria.identity_service.dto.response.TeacherBriefDTO;
import com.devteria.identity_service.dto.response.TeachingReportDTO;
import com.devteria.identity_service.entity.Attendance;
import com.devteria.identity_service.enums.AttendanceStatus;
import com.devteria.identity_service.enums.TeacherStatus;
import com.devteria.identity_service.exception.AppException;
import com.devteria.identity_service.exception.ErrorCode;
import com.devteria.identity_service.repository.AttendanceRepository;
import com.devteria.identity_service.repository.SessionRepository;
import com.devteria.identity_service.repository.TeacherRepository;
import com.devteria.identity_service.util.Texts;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;
import java.util.stream.Collectors;

/** AD-12: attendance rates and taught sessions per teacher. Admin only. */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@PreAuthorize("hasRole('ADMIN')")
public class ReportService {
    AttendanceRepository attendanceRepository;
    SessionRepository sessionRepository;
    TeacherRepository teacherRepository;
    ClassRepository classRepository;
    EnrollmentRepository enrollmentRepository;
    java.time.Clock clock;

    @Transactional(readOnly = true)
    public AttendanceReportDTO attendance(LocalDate from, LocalDate to, String classId) {
        if (from == null || to == null || to.isBefore(from)) {
            throw new AppException(ErrorCode.DATE_RANGE_INVALID);
        }
        List<Attendance> rows = attendanceRepository.findForReport(from, to, Texts.trimToNull(classId));
        Map<String, List<Attendance>> byClass = rows.stream()
                .collect(Collectors.groupingBy(a -> a.getSession().getClazz().getId(), LinkedHashMap::new, Collectors.toList()));
        Map<String, List<Attendance>> byStudent = rows.stream()
                .collect(Collectors.groupingBy(a -> a.getStudent().getId(), LinkedHashMap::new, Collectors.toList()));
        List<AttendanceReportDTO.Row> classes = byClass.values().stream()
                .map(list -> new AttendanceReportDTO.Row(list.get(0).getSession().getClazz().getId(),
                        list.get(0).getSession().getClazz().getName(), null, counts(list)))
                .sorted(Comparator.comparing(AttendanceReportDTO.Row::name))
                .toList();
        List<AttendanceReportDTO.Row> students = byStudent.values().stream()
                .map(list -> new AttendanceReportDTO.Row(list.get(0).getStudent().getId(),
                        list.get(0).getStudent().getFullName(), list.get(0).getStudent().getCode(), counts(list)))
                .sorted(Comparator.comparing(AttendanceReportDTO.Row::name))
                .toList();
        return new AttendanceReportDTO(from, to, classes, students);
    }

    /** AD-12: seats per class that isn't closed, by class name. */
    @Transactional(readOnly = true)
    public ClassOccupancyReportDTO classes() {
        LocalDate today = LocalDate.now(clock);
        List<ClassOccupancyReportDTO.Row> rows = classRepository.findAllOpen().stream()
                .map(c -> {
                    Map<EnrollmentStatus, Long> counts = enrollmentRepository
                            .findByClassId(c.getId(), ScheduleRules.CURRENT).stream()
                            .collect(Collectors.groupingBy(Enrollment::getStatus, Collectors.counting()));
                    long trial = counts.getOrDefault(EnrollmentStatus.TRIAL, 0L);
                    long active = counts.getOrDefault(EnrollmentStatus.ACTIVE, 0L);
                    long seated = trial + active;
                    return new ClassOccupancyReportDTO.Row(c.getId(), c.getName(), c.getSubject().getName(),
                            c.getTeacher().getUser().getFullName(), c.statusOn(today), c.getMaxStudents(), trial,
                            active, counts.getOrDefault(EnrollmentStatus.ON_HOLD, 0L), seated,
                            Math.max(0, c.getMaxStudents() - seated));
                })
                .sorted(Comparator.comparing(ClassOccupancyReportDTO.Row::className))
                .toList();
        return new ClassOccupancyReportDTO(rows, rows.stream().mapToLong(ClassOccupancyReportDTO.Row::seated).sum(),
                rows.stream().mapToLong(ClassOccupancyReportDTO.Row::maxStudents).sum());
    }

    /** AD-12: students new to the center and students who left it, in one month. */
    @Transactional(readOnly = true)
    public StudentFlowReportDTO studentFlow(YearMonth month) {
        Map<Student, List<Enrollment>> byStudent = enrollmentRepository.findAllWithStudentAndClass().stream()
                .collect(Collectors.groupingBy(Enrollment::getStudent));
        List<StudentFlowReportDTO.Row> newRows = new ArrayList<>();
        List<StudentFlowReportDTO.Row> leftRows = new ArrayList<>();
        byStudent.forEach((student, list) -> {
            LocalDate first = list.stream().map(Enrollment::getJoinedAt).min(Comparator.naturalOrder()).orElse(null);
            if (first != null && YearMonth.from(first).equals(month)) {
                newRows.add(new StudentFlowReportDTO.Row(student.getId(), student.getCode(), student.getFullName(),
                        first, classNames(list.stream().filter(e -> YearMonth.from(e.getJoinedAt()).equals(month)))));
            }
            boolean anyOpen = list.stream().anyMatch(e -> e.getStatus() != EnrollmentStatus.LEFT);
            LocalDate last = list.stream().map(Enrollment::getLeftAt).filter(Objects::nonNull)
                    .max(Comparator.naturalOrder()).orElse(null);
            if (!anyOpen && last != null && YearMonth.from(last).equals(month)) {
                leftRows.add(new StudentFlowReportDTO.Row(student.getId(), student.getCode(), student.getFullName(),
                        last, classNames(list.stream().filter(e -> last.equals(e.getLeftAt())))));
            }
        });
        Comparator<StudentFlowReportDTO.Row> order = Comparator.comparing(StudentFlowReportDTO.Row::date)
                .thenComparing(StudentFlowReportDTO.Row::studentCode);
        newRows.sort(order);
        leftRows.sort(order);
        return new StudentFlowReportDTO(month.toString(), newRows, leftRows);
    }

    private static String classNames(java.util.stream.Stream<Enrollment> enrollments) {
        return enrollments.map(e -> e.getClazz().getName()).distinct().sorted().collect(Collectors.joining(", "));
    }

    /** Sessions with status DONE in the month, counted for the teacher who taught them (the substitute, if any). */
    @Transactional(readOnly = true)
    public TeachingReportDTO teaching(YearMonth month) {
        Map<String, Long> done = new HashMap<>();
        for (Object[] row : sessionRepository.countDoneByTeacher(month.atDay(1), month.atEndOfMonth())) {
            done.put((String) row[0], (Long) row[1]);
        }
        List<TeachingReportDTO.Row> teachers = teacherRepository.findAll().stream()
                .filter(t -> t.getStatus() == TeacherStatus.ACTIVE || done.containsKey(t.getId()))
                .map(t -> new TeachingReportDTO.Row(t.getId(), TeacherBriefDTO.of(t).fullName(),
                        done.getOrDefault(t.getId(), 0L)))
                .sorted(Comparator.comparing(TeachingReportDTO.Row::fullName))
                .toList();
        return new TeachingReportDTO(month.toString(), teachers);
    }

    private static AttendanceCounts counts(List<Attendance> list) {
        List<AttendanceStatus> statuses = list.stream().map(Attendance::getStatus).toList();
        return AttendanceCounts.of(statuses);
    }

}
