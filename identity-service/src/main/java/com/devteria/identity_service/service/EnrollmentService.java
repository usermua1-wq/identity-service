package com.devteria.identity_service.service;

import com.devteria.identity_service.dto.request.EnrollmentRequest;
import com.devteria.identity_service.dto.request.TransferRequest;
import com.devteria.identity_service.dto.response.EnrollmentDTO;
import com.devteria.identity_service.entity.Clazz;
import com.devteria.identity_service.entity.Enrollment;
import com.devteria.identity_service.entity.EnrollmentHold;
import com.devteria.identity_service.entity.Student;
import com.devteria.identity_service.enums.AuditAction;
import com.devteria.identity_service.enums.DiscountReason;
import com.devteria.identity_service.enums.EnrollmentStatus;
import com.devteria.identity_service.enums.StudentStatus;
import com.devteria.identity_service.exception.AppException;
import com.devteria.identity_service.exception.ErrorCode;
import com.devteria.identity_service.repository.ClassRepository;
import com.devteria.identity_service.repository.EnrollmentRepository;
import com.devteria.identity_service.repository.EnrollmentHoldRepository;
import com.devteria.identity_service.repository.StudentRepository;
import com.devteria.identity_service.service.AuditSnapshots.EnrollmentSnapshot;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Set;

/**
 * AD-08: enroll, trial, hold, resume, leave and transfer. Admin only.
 * Each change checks BR-03 (free seat, no time clash) and is written to the audit log.
 */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@PreAuthorize("hasRole('ADMIN')")
public class EnrollmentService {
    EnrollmentRepository enrollmentRepository;
    EnrollmentHoldRepository enrollmentHoldRepository;
    ScheduleRules scheduleRules;
    AuditService auditService;
    RowLocks rowLocks;
    Clock clock;

    @Transactional
    public EnrollmentDTO enroll(EnrollmentRequest request) {
        Student student = rowLocks.lock(Student.class, request.studentId())
                .orElseThrow(() -> new AppException(ErrorCode.STUDENT_NOT_FOUND));
        Clazz clazz = lockClass(request.classId());
        LocalDate joinedAt = request.joinedAt() == null ? today() : request.joinedAt();
        checkCanJoin(student, clazz, joinedAt, null);

        Enrollment enrollment = enrollmentRepository.save(Enrollment.builder()
                .student(student)
                .clazz(clazz)
                .joinedAt(joinedAt)
                .status(request.trial() ? EnrollmentStatus.TRIAL : EnrollmentStatus.ACTIVE)
                .billableFrom(request.trial() ? null : joinedAt)
                .discountPercent(request.discountPercent() == null ? 0 : request.discountPercent())
                .discountReason(request.discountPercent() == null || request.discountPercent() == 0 ? null : request.discountReason())
                .build());
        auditService.record(AuditAction.CREATE, AuditService.ENROLLMENTS_TABLE, enrollment.getId(), null,
                EnrollmentSnapshot.of(enrollment));
        return EnrollmentDTO.of(enrollment);
    }

    /** After a trial, the student joins the class for real: TRIAL → ACTIVE. */
    @Transactional
    public EnrollmentDTO activate(String enrollmentId) {
        Enrollment enrollment = findEnrollment(enrollmentId);
        requireStatus(enrollment, Set.of(EnrollmentStatus.TRIAL));
        // Fees start today (or on the join day, if that is later): the trial itself is free (BR-11).
        enrollment.setBillableFrom(ScheduleRules.later(enrollment.getJoinedAt(), today()));
        return changeStatus(enrollment, EnrollmentStatus.ACTIVE, null);
    }

    /** Bảo lưu: the student pauses and frees the seat. */
    @Transactional
    public EnrollmentDTO hold(String enrollmentId) {
        Enrollment enrollment = findEnrollment(enrollmentId);
        requireStatus(enrollment, ScheduleRules.SEATED);
        enrollment.setHeldAt(today());
        enrollmentHoldRepository.save(EnrollmentHold.builder().enrollment(enrollment).fromDate(today()).build());
        return changeStatus(enrollment, EnrollmentStatus.ON_HOLD, null);
    }

    /** Back from a hold: needs a free seat and no time clash again. */
    @Transactional
    public EnrollmentDTO resume(String enrollmentId) {
        Enrollment enrollment = findEnrollment(enrollmentId);
        requireStatus(enrollment, Set.of(EnrollmentStatus.ON_HOLD));
        rowLocks.refresh(enrollment.getStudent());
        Clazz clazz = lockClass(enrollment.getClazz().getId());
        if (clazz.isClosed()) {
            throw new AppException(ErrorCode.CLASS_CLOSED);
        }
        scheduleRules.checkSeatFree(clazz);
        Student student = enrollment.getStudent();
        LocalDate from = ScheduleRules.later(ScheduleRules.later(clazz.getStartDate(), enrollment.getJoinedAt()), today());
        if (!from.isAfter(clazz.getEndDate())) {
            scheduleRules.checkStudentFree(student.getId(), student.getFullName(), from, clazz.getEndDate(),
                    Schedules.slots(clazz.getSchedules()), clazz.getId(), enrollment.getId());
        }
        enrollment.setHeldAt(null);
        closeHold(enrollment, today());
        if (enrollment.getBillableFrom() == null) {
            // Held while still on trial: coming back means joining for real, so fees start now.
            enrollment.setBillableFrom(today());
        }
        return changeStatus(enrollment, EnrollmentStatus.ACTIVE, null);
    }

    /** Cho nghỉ học: the enrollment ends on the given day (default today). */
    @Transactional
    public EnrollmentDTO leave(String enrollmentId, LocalDate date) {
        Enrollment enrollment = findEnrollment(enrollmentId);
        requireStatus(enrollment, ScheduleRules.CURRENT);
        LocalDate leftAt = date == null ? today() : date;
        if (leftAt.isBefore(enrollment.getJoinedAt())) {
            throw new AppException(ErrorCode.DATE_RANGE_INVALID);
        }
        closeHold(enrollment, leftAt);
        return changeStatus(enrollment, EnrollmentStatus.LEFT, leftAt);
    }

    /**
     * Chuyển lớp: the old enrollment ends (LEFT, leftAt = date) and a new one starts in the other class on the
     * same day. The old row stays as history; the new one points back to it.
     */
    @Transactional
    public EnrollmentDTO transfer(String enrollmentId, TransferRequest request) {
        Enrollment old = findEnrollment(enrollmentId);
        requireStatus(old, ScheduleRules.CURRENT);
        rowLocks.refresh(old.getStudent());
        Clazz target = lockClass(request.toClassId());
        if (target.getId().equals(old.getClazz().getId())) {
            throw new AppException(ErrorCode.ALREADY_ENROLLED);
        }
        LocalDate date = request.date() == null ? today() : request.date();
        if (date.isBefore(old.getJoinedAt())) {
            throw new AppException(ErrorCode.DATE_RANGE_INVALID);
        }
        checkCanJoin(old.getStudent(), target, date, old.getId());

        EnrollmentSnapshot before = EnrollmentSnapshot.of(old);
        EnrollmentStatus newStatus = old.getStatus() == EnrollmentStatus.TRIAL
                ? EnrollmentStatus.TRIAL : EnrollmentStatus.ACTIVE;
        old.setStatus(EnrollmentStatus.LEFT);
        old.setLeftAt(date);
        closeHold(old, date);
        enrollmentRepository.save(old);
        auditService.record(AuditAction.UPDATE, AuditService.ENROLLMENTS_TABLE, old.getId(), before,
                EnrollmentSnapshot.of(old));

        Enrollment moved = enrollmentRepository.save(Enrollment.builder()
                .student(old.getStudent())
                .clazz(target)
                .joinedAt(date)
                .status(newStatus)
                .discountPercent(old.getDiscountPercent())
                .discountReason(old.getDiscountReason())
                .billableFrom(newStatus == EnrollmentStatus.TRIAL ? null : date)
                .transferredFromId(old.getId())
                .build());
        auditService.record(AuditAction.CREATE, AuditService.ENROLLMENTS_TABLE, moved.getId(), null,
                EnrollmentSnapshot.of(moved));
        return EnrollmentDTO.of(moved);
    }

    @Transactional
    public EnrollmentDTO updateDiscount(String enrollmentId, int discountPercent, DiscountReason reason) {
        Enrollment enrollment = findEnrollment(enrollmentId);
        EnrollmentSnapshot before = EnrollmentSnapshot.of(enrollment);
        enrollment.setDiscountPercent(discountPercent);
        enrollment.setDiscountReason(discountPercent == 0 ? null : reason);
        enrollmentRepository.save(enrollment);
        auditService.record(AuditAction.UPDATE, AuditService.ENROLLMENTS_TABLE, enrollmentId, before,
                EnrollmentSnapshot.of(enrollment));
        return EnrollmentDTO.of(enrollment);
    }

    /** Ends the open hold, if any: fees resume from that day (BR-12). */
    private void closeHold(Enrollment enrollment, LocalDate day) {
        enrollmentHoldRepository.findFirstByEnrollmentIdAndToDateIsNull(enrollment.getId()).ifPresent(hold -> {
            hold.setToDate(day);
            enrollmentHoldRepository.save(hold);
        });
    }

    /**
     * BR-03 and the basics: the student is active, the class is open and not over on that day, the student isn't
     * in the class already, a seat is free, and no other class of the student clashes.
     */
    private void checkCanJoin(Student student, Clazz clazz, LocalDate joinedAt, String ignoreEnrollmentId) {
        if (student.getStatus() != StudentStatus.ACTIVE) {
            throw new AppException(ErrorCode.STUDENT_INACTIVE);
        }
        if (clazz.isClosed()) {
            throw new AppException(ErrorCode.CLASS_CLOSED);
        }
        if (joinedAt.isAfter(clazz.getEndDate())) {
            throw new AppException(ErrorCode.DATE_RANGE_INVALID);
        }
        if (enrollmentRepository.existsByStudentIdAndClazzIdAndStatusIn(student.getId(), clazz.getId(),
                ScheduleRules.CURRENT)) {
            throw new AppException(ErrorCode.ALREADY_ENROLLED);
        }
        scheduleRules.checkSeatFree(clazz);
        scheduleRules.checkStudentFree(student.getId(), student.getFullName(),
                ScheduleRules.later(clazz.getStartDate(), joinedAt), clazz.getEndDate(),
                Schedules.slots(clazz.getSchedules()), null, ignoreEnrollmentId);
    }

    private EnrollmentDTO changeStatus(Enrollment enrollment, EnrollmentStatus status, LocalDate leftAt) {
        EnrollmentSnapshot before = EnrollmentSnapshot.of(enrollment);
        enrollment.setStatus(status);
        if (leftAt != null) {
            enrollment.setLeftAt(leftAt);
        }
        enrollmentRepository.save(enrollment);
        auditService.record(AuditAction.UPDATE, AuditService.ENROLLMENTS_TABLE, enrollment.getId(), before,
                EnrollmentSnapshot.of(enrollment));
        return EnrollmentDTO.of(enrollment);
    }

    private static void requireStatus(Enrollment enrollment, Set<EnrollmentStatus> allowed) {
        if (!allowed.contains(enrollment.getStatus())) {
            throw new AppException(ErrorCode.ENROLLMENT_STATUS_INVALID);
        }
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }

    /** Seats are counted under this lock, so two students can't take the last one at once. */
    private Clazz lockClass(String id) {
        return rowLocks.lock(Clazz.class, id).orElseThrow(() -> new AppException(ErrorCode.CLASS_NOT_FOUND));
    }

    private Enrollment findEnrollment(String id) {
        return enrollmentRepository.findById(id).orElseThrow(() -> new AppException(ErrorCode.ENROLLMENT_NOT_FOUND));
    }
}
