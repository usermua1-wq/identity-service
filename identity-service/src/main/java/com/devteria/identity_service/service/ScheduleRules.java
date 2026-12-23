package com.devteria.identity_service.service;

import com.devteria.identity_service.entity.Room;
import com.devteria.identity_service.entity.Teacher;
import com.devteria.identity_service.entity.Clazz;
import com.devteria.identity_service.entity.Enrollment;
import com.devteria.identity_service.enums.EnrollmentStatus;
import com.devteria.identity_service.exception.AppException;
import com.devteria.identity_service.exception.ErrorCode;
import com.devteria.identity_service.repository.ClassRepository;
import com.devteria.identity_service.repository.EnrollmentRepository;
import com.devteria.identity_service.service.Schedules.Clash;
import com.devteria.identity_service.service.Schedules.Slot;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * BR-03 and BR-04. The messages are in Vietnamese and name the other class, the day and the time,
 * because the spec asks for a clear message and the frontend shows them as they are.
 */
@Component
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ScheduleRules {
    /** Enrollments that take a seat and count for time clashes. ON_HOLD frees the seat. */
    public static final Set<EnrollmentStatus> SEATED = EnumSet.of(EnrollmentStatus.TRIAL, EnrollmentStatus.ACTIVE);
    /** Enrollments that haven't ended. */
    public static final Set<EnrollmentStatus> CURRENT =
            EnumSet.of(EnrollmentStatus.TRIAL, EnrollmentStatus.ACTIVE, EnrollmentStatus.ON_HOLD);

    ClassRepository classRepository;
    EnrollmentRepository enrollmentRepository;
    RowLocks rowLocks;

    /**
     * BR-04: neither the teacher nor the room may have another open class at an overlapping time
     * on a day both classes are open. Locks both, so two classes can't take the same hours at once.
     *
     * @param classId the class being edited (left out of the search), or null for a new class
     */
    public void checkTeacherAndRoomFree(String classId, String teacherId, String roomId, LocalDate start,
                                        LocalDate end, List<Slot> slots) {
        rowLocks.lock(Teacher.class, teacherId);
        rowLocks.lock(Room.class, roomId);
        List<Clazz> candidates = classRepository.findOpenOverlapping(classId == null ? "" : classId, start, end,
                teacherId, roomId);
        for (Clazz other : candidates) {
            Optional<Clash> clash = Schedules.findClash(start, end, slots, other.getStartDate(), other.getEndDate(),
                    Schedules.slots(other.getSchedules()));
            if (clash.isEmpty()) {
                continue;
            }
            String when = describe(clash.get(), other);
            if (other.getTeacher().getId().equals(teacherId)) {
                throw new AppException(ErrorCode.TEACHER_SCHEDULE_CONFLICT,
                        "Giáo viên đã dạy lớp \"%s\" vào %s.".formatted(other.getName(), when));
            }
            throw new AppException(ErrorCode.ROOM_SCHEDULE_CONFLICT,
                    "Phòng %s đã có lớp \"%s\" vào %s.".formatted(other.getRoom().getName(), other.getName(), when));
        }
    }

    /** BR-03: the class has a free seat. */
    public void checkSeatFree(Clazz clazz) {
        long seated = enrollmentRepository.countByClazzIdAndStatusIn(clazz.getId(), SEATED);
        if (seated >= clazz.getMaxStudents()) {
            throw new AppException(ErrorCode.CLASS_FULL, "Lớp \"%s\" đã đủ sĩ số (%d/%d học sinh)."
                    .formatted(clazz.getName(), seated, clazz.getMaxStudents()));
        }
    }

    /**
     * BR-03: the student has no other class (TRIAL or ACTIVE) at an overlapping time
     * while both are open.
     *
     * @param from              first day the student would attend the class
     * @param ignoreClassId     a class to leave out (the class itself when its schedule changes), or null
     * @param ignoreEnrollmentId an enrollment to leave out (the one being transferred), or null
     */
    public void checkStudentFree(String studentId, String studentName, LocalDate from, LocalDate to, List<Slot> slots,
                                 String ignoreClassId, String ignoreEnrollmentId) {
        for (Enrollment enrollment : enrollmentRepository.findOpenByStudentId(studentId, SEATED)) {
            Clazz other = enrollment.getClazz();
            if (other.getId().equals(ignoreClassId) || enrollment.getId().equals(ignoreEnrollmentId)) {
                continue;
            }
            LocalDate otherFrom = later(other.getStartDate(), enrollment.getJoinedAt());
            Optional<Clash> clash = Schedules.findClash(from, to, slots, otherFrom, other.getEndDate(),
                    Schedules.slots(other.getSchedules()));
            if (clash.isPresent()) {
                throw new AppException(ErrorCode.STUDENT_SCHEDULE_CONFLICT,
                        "Học sinh %s đang học lớp \"%s\" vào %s, trùng giờ."
                                .formatted(studentName, other.getName(), describe(clash.get(), other)));
            }
        }
    }

    static LocalDate later(LocalDate a, LocalDate b) {
        return a.isAfter(b) ? a : b;
    }

    private static String describe(Clash clash, Clazz other) {
        return "%s (lớp đó học từ %s đến %s)".formatted(clash.otherSlot().label(),
                Schedules.formatDate(other.getStartDate()), Schedules.formatDate(other.getEndDate()));
    }
}
