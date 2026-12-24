package com.devteria.identity_service.service;

import com.devteria.identity_service.dto.internal.ReportData;
import com.devteria.identity_service.dto.response.TeacherBriefDTO;
import com.devteria.identity_service.entity.Enrollment;
import com.devteria.identity_service.enums.EnrollmentStatus;
import com.devteria.identity_service.enums.TeacherStatus;
import com.devteria.identity_service.repository.*;
import com.devteria.identity_service.util.Texts;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** The data behind the AD-12 reports, for report-service, which does the reports themselves and the Admin check. */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@PreAuthorize("hasRole('SERVICE')")
@Transactional(readOnly = true)
public class ReportDataService {
    AttendanceRepository attendanceRepository;
    SessionRepository sessionRepository;
    TeacherRepository teacherRepository;
    ClassRepository classRepository;
    EnrollmentRepository enrollmentRepository;
    Clock clock;

    public List<ReportData.AttendanceRow> attendance(LocalDate from, LocalDate to, String classId) {
        return attendanceRepository.countForReport(from, to, Texts.trimToNull(classId));
    }

    public List<ReportData.ClassRow> classes() {
        LocalDate today = LocalDate.now(clock);
        return classRepository.findAllOpen().stream().map(c -> {
            Map<EnrollmentStatus, Long> counts = enrollmentRepository
                    .findByClassId(c.getId(), ScheduleRules.CURRENT).stream()
                    .collect(Collectors.groupingBy(Enrollment::getStatus, Collectors.counting()));
            return new ReportData.ClassRow(c.getId(), c.getName(), c.getSubject().getName(),
                    c.getTeacher().getUser().getFullName(), c.statusOn(today), c.getMaxStudents(),
                    counts.getOrDefault(EnrollmentStatus.TRIAL, 0L), counts.getOrDefault(EnrollmentStatus.ACTIVE, 0L),
                    counts.getOrDefault(EnrollmentStatus.ON_HOLD, 0L));
        }).toList();
    }

    /** Every enrollment ever: who is new or gone in a month depends on all of a student's classes. */
    public List<ReportData.EnrollmentRow> enrollments() {
        return enrollmentRepository.findForReport();
    }

    /** Sessions DONE in the month per teacher who taught them (the substitute, if any); active teachers with none too. */
    public List<ReportData.TeacherRow> teaching(YearMonth month) {
        Map<String, Long> done = new HashMap<>();
        for (Object[] row : sessionRepository.countDoneByTeacher(month.atDay(1), month.atEndOfMonth())) {
            done.put((String) row[0], (Long) row[1]);
        }
        return teacherRepository.findAll().stream()
                .filter(t -> t.getStatus() == TeacherStatus.ACTIVE || done.containsKey(t.getId()))
                .map(t -> new ReportData.TeacherRow(t.getId(), TeacherBriefDTO.of(t).fullName(),
                        done.getOrDefault(t.getId(), 0L)))
                .toList();
    }
}
