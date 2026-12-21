package com.devteria.identity_service.service;

import com.devteria.identity_service.entity.AbsenceNotice;
import com.devteria.identity_service.entity.Attendance;
import com.devteria.identity_service.entity.Enrollment;
import com.devteria.identity_service.entity.Session;
import com.devteria.identity_service.entity.Student;
import com.devteria.identity_service.enums.AbsenceStatus;
import com.devteria.identity_service.enums.EnrollmentStatus;
import com.devteria.identity_service.enums.SessionType;
import com.devteria.identity_service.repository.AbsenceNoticeRepository;
import com.devteria.identity_service.repository.AttendanceRepository;
import com.devteria.identity_service.repository.EnrollmentRepository;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.*;

/**
 * Who belongs on a session's attendance list: the class's students on that day (not yet joined, on hold or left
 * are out), students assigned to it as a makeup, and anyone already marked.
 */
@Component
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class Rosters {
    EnrollmentRepository enrollmentRepository;
    AbsenceNoticeRepository absenceNoticeRepository;
    AttendanceRepository attendanceRepository;

    /** notice: the student's active absence notice for this session, if any. */
    public record Entry(Student student, boolean guest, AbsenceNotice notice, Attendance attendance) {
    }

    /** In the class on that day: joined, not left, not on hold since then. */
    public static boolean inClassOn(Enrollment e, LocalDate date) {
        if (e.getJoinedAt().isAfter(date)) {
            return false;
        }
        if (e.getStatus() == EnrollmentStatus.LEFT) {
            return e.getLeftAt() != null && e.getLeftAt().isAfter(date);
        }
        if (e.getStatus() == EnrollmentStatus.ON_HOLD) {
            return e.getHeldAt() != null && e.getHeldAt().isAfter(date);
        }
        return true;
    }

    public List<Entry> of(Session session) {
        Map<String, Student> students = new LinkedHashMap<>();
        Set<String> guests = new HashSet<>();
        if (session.getType() == SessionType.REGULAR || session.isWholeClass()) {
            for (Enrollment e : enrollmentRepository.findByClassId(session.getClazz().getId(),
                    EnumSet.allOf(EnrollmentStatus.class))) {
                if (inClassOn(e, session.getDate())) {
                    students.putIfAbsent(e.getStudent().getId(), e.getStudent());
                }
            }
        }
        for (AbsenceNotice makeup : absenceNoticeRepository.findByMakeupSessionId(session.getId(), AbsenceStatus.ACTIVE)) {
            if (students.putIfAbsent(makeup.getStudent().getId(), makeup.getStudent()) == null) {
                guests.add(makeup.getStudent().getId());
            }
        }
        Map<String, Attendance> marks = new HashMap<>();
        for (Attendance a : attendanceRepository.findBySessionId(session.getId())) {
            marks.put(a.getStudent().getId(), a);
            students.putIfAbsent(a.getStudent().getId(), a.getStudent());
        }
        Map<String, AbsenceNotice> notices = new HashMap<>();
        for (AbsenceNotice n : absenceNoticeRepository.findBySessionIdAndStatus(session.getId(), AbsenceStatus.ACTIVE)) {
            notices.put(n.getStudent().getId(), n);
        }
        return students.values().stream()
                .sorted(Comparator.comparing(Student::getFullName))
                .map(s -> new Entry(s, guests.contains(s.getId()), notices.get(s.getId()), marks.get(s.getId())))
                .toList();
    }

    /** Whether the student is in the session's class on that day (not counting makeup guests). */
    public boolean isMember(Session session, String studentId) {
        return enrollmentRepository.findAllByStudentId(studentId).stream()
                .anyMatch(e -> e.getClazz().getId().equals(session.getClazz().getId()) && inClassOn(e, session.getDate()));
    }
}
