package com.devteria.identity_service.service;

import com.devteria.identity_service.dto.response.*;
import com.devteria.identity_service.entity.AbsenceNotice;
import com.devteria.identity_service.entity.Attendance;
import com.devteria.identity_service.entity.Enrollment;
import com.devteria.identity_service.entity.Session;
import com.devteria.identity_service.enums.AbsenceStatus;
import com.devteria.identity_service.enums.AttendanceStatus;
import com.devteria.identity_service.enums.SessionType;
import com.devteria.identity_service.repository.AbsenceNoticeRepository;
import com.devteria.identity_service.repository.AttendanceRepository;
import com.devteria.identity_service.repository.SessionRepository;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;
import com.devteria.identity_service.exception.AppException;
import com.devteria.identity_service.exception.ErrorCode;
import com.devteria.identity_service.repository.AccountStudentRepository;
import com.devteria.identity_service.repository.EnrollmentRepository;
import com.devteria.identity_service.repository.StudentRepository;
import com.devteria.identity_service.security.CurrentUserProvider;
import com.devteria.identity_service.security.DataScopeService;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;

/** PH-01/03: what a FAMILY account sees. Only the students linked to it. */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@PreAuthorize("hasRole('FAMILY')")
public class FamilyPortalService {
    AccountStudentRepository accountStudentRepository;
    StudentRepository studentRepository;
    EnrollmentRepository enrollmentRepository;
    SessionRepository sessionRepository;
    AbsenceNoticeRepository absenceNoticeRepository;
    AttendanceRepository attendanceRepository;
    CurrentUserProvider currentUserProvider;
    DataScopeService dataScopeService;
    Clock clock;

    /** PH-01: the students to choose from. */
    @Transactional(readOnly = true)
    public List<StudentProfileDTO> getMyStudents() {
        String userId = currentUserProvider.getCurrentUser().getId();
        return accountStudentRepository.findByUserId(userId).stream()
                .map(link -> StudentProfileDTO.of(link.getStudent()))
                .toList();
    }

    @Transactional(readOnly = true)
    public StudentProfileDTO getStudent(String studentId) {
        dataScopeService.checkStudentAccess(studentId);
        return StudentProfileDTO.of(studentRepository.findById(studentId)
                .orElseThrow(() -> new AppException(ErrorCode.STUDENT_NOT_FOUND)));
    }

    /** PH-03: the classes the student is in now (trial, active, on hold). */
    @Transactional(readOnly = true)
    public List<StudentClassDTO> getStudentClasses(String studentId) {
        dataScopeService.checkStudentAccess(studentId);
        LocalDate today = LocalDate.now(clock);
        return enrollmentRepository.findByStudentId(studentId, ScheduleRules.CURRENT).stream()
                .map(e -> StudentClassDTO.of(e, today))
                .toList();
    }

    /**
     * PH-04: the student's sessions in [from, to] across all classes, cancelled and moved ones included, plus
     * sessions the student attends as a makeup.
     */
    @Transactional(readOnly = true)
    public List<StudentSessionDTO> getStudentSessions(String studentId, LocalDate from, LocalDate to) {
        dataScopeService.checkStudentAccess(studentId);
        if (from == null || to == null || to.isBefore(from) || ChronoUnit.DAYS.between(from, to) > 62) {
            throw new AppException(ErrorCode.DATE_RANGE_INVALID);
        }
        List<Enrollment> enrollments = enrollmentRepository.findAllByStudentId(studentId);
        Set<String> classIds = enrollments.stream().map(e -> e.getClazz().getId()).collect(Collectors.toSet());
        Map<String, Session> sessions = new LinkedHashMap<>();
        if (!classIds.isEmpty()) {
            for (Session s : sessionRepository.findByClazzIdInAndDateBetweenOrderByDateAscStartTimeAsc(classIds, from, to)) {
                boolean forClass = s.getType() == SessionType.REGULAR || s.isWholeClass();
                boolean member = enrollments.stream().anyMatch(e ->
                        e.getClazz().getId().equals(s.getClazz().getId()) && Rosters.inClassOn(e, s.getDate()));
                if (forClass && member) {
                    sessions.put(s.getId(), s);
                }
            }
        }
        Set<String> guestOf = new HashSet<>();
        for (AbsenceNotice makeup : absenceNoticeRepository.findMakeupsForStudent(studentId, from, to)) {
            sessions.put(makeup.getMakeupSession().getId(), makeup.getMakeupSession());
            guestOf.add(makeup.getMakeupSession().getId());
        }
        Map<String, String> notices = new HashMap<>();
        for (AbsenceNotice n : absenceNoticeRepository.findByStudentId(studentId)) {
            if (n.getStatus() == AbsenceStatus.ACTIVE) {
                notices.put(n.getSession().getId(), n.getId());
            }
        }
        Map<String, AttendanceStatus> marks = new HashMap<>();
        for (Attendance a : attendanceRepository.findByStudent(studentId, from, to)) {
            marks.put(a.getSession().getId(), a.getStatus());
        }
        return sessions.values().stream()
                .sorted(Comparator.comparing(Session::getDate).thenComparing(Session::getStartTime))
                .map(s -> new StudentSessionDTO(SessionDTO.of(s), notices.get(s.getId()), guestOf.contains(s.getId()),
                        marks.get(s.getId())))
                .toList();
    }

    /** PH-05: one month of attendance with totals. */
    @Transactional(readOnly = true)
    public StudentAttendanceDTO getStudentAttendance(String studentId, YearMonth month) {
        dataScopeService.checkStudentAccess(studentId);
        List<Attendance> rows = attendanceRepository.findByStudent(studentId, month.atDay(1), month.atEndOfMonth());
        return new StudentAttendanceDTO(month.toString(),
                AttendanceCounts.of(rows.stream().map(Attendance::getStatus).toList()),
                rows.stream().map(AttendanceRecordDTO::of).toList());
    }
}
