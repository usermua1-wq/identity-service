package com.devteria.identity_service.service;

import com.devteria.identity_service.dto.request.AbsenceRequest;
import com.devteria.identity_service.dto.response.AbsenceDTO;
import com.devteria.identity_service.dto.response.PageDTO;
import com.devteria.identity_service.dto.response.SessionDTO;
import com.devteria.identity_service.entity.AbsenceNotice;
import com.devteria.identity_service.entity.Session;
import com.devteria.identity_service.entity.Student;
import com.devteria.identity_service.enums.*;
import com.devteria.identity_service.exception.AppException;
import com.devteria.identity_service.exception.ErrorCode;
import com.devteria.identity_service.repository.AbsenceNoticeRepository;
import com.devteria.identity_service.repository.AttendanceRepository;
import com.devteria.identity_service.repository.SessionRepository;
import com.devteria.identity_service.repository.StudentRepository;
import com.devteria.identity_service.security.CurrentUserProvider;
import com.devteria.identity_service.security.DataScopeService;
import com.devteria.identity_service.service.AuditSnapshots.AbsenceSnapshot;
import com.devteria.identity_service.util.Texts;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/** PH-06: families report absences (BR-06). AD-09: the Admin gives makeups (BR-07). */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AbsenceService {
    private static final int MAKEUP_OPTION_WEEKS = 8;

    AbsenceNoticeRepository absenceNoticeRepository;
    SessionRepository sessionRepository;
    StudentRepository studentRepository;
    AttendanceRepository attendanceRepository;
    Rosters rosters;
    DataScopeService dataScopeService;
    CurrentUserProvider currentUserProvider;
    NotificationService notificationService;
    AuditService auditService;
    RowLocks rowLocks;
    SettingsService settingsService;
    Clock clock;

    // ----- Family (PH-06) -----

    /** Reports one or more sessions, all or nothing. Each must start later than now plus the configured lead. */
    @PreAuthorize("hasRole('FAMILY')")
    @Transactional
    public List<AbsenceDTO> report(String studentId, AbsenceRequest request) {
        dataScopeService.checkStudentAccess(studentId);
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new AppException(ErrorCode.STUDENT_NOT_FOUND));
        String userId = currentUserProvider.getCurrentUser().getId();
        List<AbsenceDTO> created = new ArrayList<>();
        for (String sessionId : new LinkedHashSet<>(request.sessionIds())) {
            Session session = sessionRepository.findById(sessionId)
                    .orElseThrow(() -> new AppException(ErrorCode.SESSION_NOT_FOUND));
            if (session.getStatus() != SessionStatus.SCHEDULED || !rosters.isMember(session, studentId)) {
                throw new AppException(ErrorCode.STUDENT_NOT_IN_SESSION);
            }
            requireBeforeDeadline(session);
            if (absenceNoticeRepository.existsByStudentIdAndSessionIdAndStatus(studentId, sessionId, AbsenceStatus.ACTIVE)) {
                throw new AppException(ErrorCode.ABSENCE_EXISTED);
            }
            AbsenceNotice notice = absenceNoticeRepository.save(AbsenceNotice.builder()
                    .student(student)
                    .session(session)
                    .reason(Texts.trimToNull(request.reason()))
                    .createdBy(userId)
                    .createdAt(clock.instant())
                    .status(AbsenceStatus.ACTIVE)
                    .build());
            auditService.record(AuditAction.CREATE, AuditService.ABSENCE_NOTICES_TABLE, notice.getId(), null,
                    AbsenceSnapshot.of(notice));
            created.add(AbsenceDTO.of(notice));
        }
        return created;
    }

    /** Withdraws a notice before the session starts; a makeup given for it is withdrawn too. */
    @PreAuthorize("hasRole('FAMILY')")
    @Transactional
    public AbsenceDTO cancel(String noticeId) {
        AbsenceNotice notice = findNotice(noticeId);
        dataScopeService.checkStudentAccess(notice.getStudent().getId());
        if (notice.getStatus() != AbsenceStatus.ACTIVE) {
            throw new AppException(ErrorCode.ABSENCE_NOT_FOUND);
        }
        requireBeforeDeadline(notice.getSession());
        AbsenceSnapshot before = AbsenceSnapshot.of(notice);
        notice.setStatus(AbsenceStatus.CANCELLED);
        notice.setMakeupSession(null);
        absenceNoticeRepository.save(notice);
        auditService.record(AuditAction.CANCEL, AuditService.ABSENCE_NOTICES_TABLE, noticeId, before,
                AbsenceSnapshot.of(notice));
        return AbsenceDTO.of(notice);
    }

    @PreAuthorize("hasRole('FAMILY')")
    @Transactional(readOnly = true)
    public List<AbsenceDTO> getForStudent(String studentId) {
        dataScopeService.checkStudentAccess(studentId);
        return absenceNoticeRepository.findByStudentId(studentId).stream().map(AbsenceDTO::of).toList();
    }

    // ----- Admin (AD-09) -----

    /** hasMakeup: true = only those with a makeup, false = only those still waiting. Dates filter the missed session. */
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public PageDTO<AbsenceDTO> search(AbsenceStatus status, Boolean hasMakeup, String classId, LocalDate from,
                                      LocalDate to, Pageable pageable) {
        Specification<AbsenceNotice> spec = (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            Join<AbsenceNotice, Session> session = root.join("session");
            if (status != null) p.add(cb.equal(root.get("status"), status));
            if (hasMakeup != null) p.add(hasMakeup ? cb.isNotNull(root.get("makeupSession")) : cb.isNull(root.get("makeupSession")));
            if (Texts.trimToNull(classId) != null) p.add(cb.equal(session.get("clazz").get("id"), classId));
            if (from != null) p.add(cb.greaterThanOrEqualTo(session.get("date"), from));
            if (to != null) p.add(cb.lessThanOrEqualTo(session.get("date"), to));
            return cb.and(p.toArray(Predicate[]::new));
        };
        return PageDTO.of(absenceNoticeRepository.findAll(spec, pageable), AbsenceDTO::of);
    }

    /** Sessions that could take the student as a makeup: same subject, not started, a free seat. */
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public List<SessionDTO> makeupOptions(String noticeId) {
        AbsenceNotice notice = findNotice(noticeId);
        LocalDate today = LocalDate.now(clock);
        String subjectId = notice.getSession().getClazz().getSubject().getId();
        String studentId = notice.getStudent().getId();
        Specification<Session> spec = (root, query, cb) -> cb.and(
                cb.between(root.get("date"), today, today.plusWeeks(MAKEUP_OPTION_WEEKS)),
                cb.equal(root.get("status"), SessionStatus.SCHEDULED),
                cb.equal(root.get("clazz").get("subject").get("id"), subjectId),
                cb.notEqual(root.get("id"), notice.getSession().getId()));
        return sessionRepository.findAll(spec, Sort.by("date", "startTime")).stream()
                .filter(s -> s.startsAt(clock.getZone()).isAfter(clock.instant()))
                .filter(s -> {
                    List<Rosters.Entry> roster = rosters.of(s);
                    return roster.size() < s.getRoom().getCapacity()
                            && roster.stream().noneMatch(e -> e.student().getId().equals(studentId));
                })
                .map(SessionDTO::of)
                .toList();
    }

    /**
     * BR-07: only a notified absence gets a makeup; at most the configured number per student, per class, per month
     * of the missed session; the makeup session must be the same subject, not started, with a free seat in its room.
     */
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public AbsenceDTO assignMakeup(String noticeId, String sessionId) {
        AbsenceNotice notice = findNotice(noticeId);
        if (notice.getStatus() != AbsenceStatus.ACTIVE) {
            throw new AppException(ErrorCode.MAKEUP_NOT_ALLOWED, "The absence notice was withdrawn");
        }
        Session missed = notice.getSession();
        String studentId = notice.getStudent().getId();
        // The student's monthly limit and the room's free places are both counted below.
        rowLocks.refresh(notice.getStudent());
        attendanceRepository.findBySessionIdAndStudentId(missed.getId(), studentId).ifPresent(a -> {
            if (a.getStatus() != AttendanceStatus.ABSENT_NOTIFIED) {
                throw new AppException(ErrorCode.MAKEUP_NOT_ALLOWED, "Only a notified absence gets a makeup");
            }
        });
        Session target = rowLocks.lock(Session.class, sessionId)
                .orElseThrow(() -> new AppException(ErrorCode.SESSION_NOT_FOUND));
        if (target.getId().equals(missed.getId()) || target.getStatus() != SessionStatus.SCHEDULED
                || !target.startsAt(clock.getZone()).isAfter(clock.instant())
                || !target.getClazz().getSubject().getId().equals(missed.getClazz().getSubject().getId())) {
            throw new AppException(ErrorCode.MAKEUP_NOT_ALLOWED,
                    "The makeup must be a later session of the same subject");
        }
        boolean alreadyThere = rosters.of(target).stream().anyMatch(e -> e.student().getId().equals(studentId));
        if (alreadyThere) {
            throw new AppException(ErrorCode.MAKEUP_NOT_ALLOWED, "The student is already in that session");
        }
        if (rosters.of(target).size() >= target.getRoom().getCapacity()) {
            throw new AppException(ErrorCode.SESSION_FULL, "Phòng %s đã đủ %d chỗ ở buổi này."
                    .formatted(target.getRoom().getName(), target.getRoom().getCapacity()));
        }
        YearMonth month = YearMonth.from(missed.getDate());
        long used = absenceNoticeRepository.countMakeups(studentId, missed.getClazz().getId(), month.atDay(1),
                month.atEndOfMonth(), noticeId);
        if (used >= settingsService.get(com.devteria.identity_service.enums.SettingKey.MAX_MAKEUPS_PER_MONTH)) {
            throw new AppException(ErrorCode.MAKEUP_LIMIT,
                    "Học sinh %s đã được xếp %d buổi bù cho lớp \"%s\" trong tháng %s (tối đa %d)."
                            .formatted(notice.getStudent().getFullName(), used, missed.getClazz().getName(),
                                    month.getMonthValue() + "/" + month.getYear(), settingsService.get(com.devteria.identity_service.enums.SettingKey.MAX_MAKEUPS_PER_MONTH)));
        }

        AbsenceSnapshot before = AbsenceSnapshot.of(notice);
        notice.setMakeupSession(target);
        absenceNoticeRepository.save(notice);
        auditService.record(AuditAction.UPDATE, AuditService.ABSENCE_NOTICES_TABLE, noticeId, before,
                AbsenceSnapshot.of(notice));
        notificationService.notifyFamilies(studentId, NotificationType.MAKEUP_SCHEDULED,
                "Lịch học bù: " + notice.getStudent().getFullName(),
                "Buổi bù cho ngày %s: lớp \"%s\" ngày %s lúc %s–%s, phòng %s.".formatted(
                        Schedules.formatDate(missed.getDate()), target.getClazz().getName(),
                        Schedules.formatDate(target.getDate()), target.getStartTime(), target.getEndTime(),
                        target.getRoom().getName()),
                target.getId());
        return AbsenceDTO.of(notice);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public AbsenceDTO removeMakeup(String noticeId) {
        AbsenceNotice notice = findNotice(noticeId);
        if (notice.getMakeupSession() == null) {
            return AbsenceDTO.of(notice);
        }
        AbsenceSnapshot before = AbsenceSnapshot.of(notice);
        Session old = notice.getMakeupSession();
        notice.setMakeupSession(null);
        absenceNoticeRepository.save(notice);
        auditService.record(AuditAction.UPDATE, AuditService.ABSENCE_NOTICES_TABLE, noticeId, before,
                AbsenceSnapshot.of(notice));
        notificationService.notifyFamilies(notice.getStudent().getId(), NotificationType.MAKEUP_REMOVED,
                "Hủy lịch học bù: " + notice.getStudent().getFullName(),
                "Buổi bù ngày %s lớp \"%s\" đã được hủy.".formatted(Schedules.formatDate(old.getDate()),
                        old.getClazz().getName()),
                old.getId());
        return AbsenceDTO.of(notice);
    }

    private void requireBeforeDeadline(Session session) {
        if (!clock.instant().isBefore(session.startsAt(clock.getZone()).minus(settingsService.absenceNoticeLead()))) {
            throw new AppException(ErrorCode.ABSENCE_TOO_LATE);
        }
    }

    private AbsenceNotice findNotice(String id) {
        return absenceNoticeRepository.findById(id).orElseThrow(() -> new AppException(ErrorCode.ABSENCE_NOT_FOUND));
    }
}
