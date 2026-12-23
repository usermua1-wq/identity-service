package com.devteria.identity_service.service;

import com.devteria.identity_service.entity.Room;
import com.devteria.identity_service.entity.Teacher;
import com.devteria.identity_service.entity.ClassSchedule;
import com.devteria.identity_service.entity.Clazz;
import com.devteria.identity_service.entity.Session;
import com.devteria.identity_service.exception.AppException;
import com.devteria.identity_service.exception.ErrorCode;
import com.devteria.identity_service.repository.ClassRepository;
import com.devteria.identity_service.repository.SessionRepository;
import com.devteria.identity_service.service.Schedules.Slot;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * BR-04 for one session (a moved session, a makeup, a substitute): the teacher and the room must be free on that
 * day at that time, both from other sessions and from weekly slots whose sessions aren't generated yet.
 */
@Component
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class SessionRules {
    SessionRepository sessionRepository;
    ClassRepository classRepository;
    RowLocks rowLocks;

    public void checkFree(String sessionId, LocalDate date, LocalTime start, LocalTime end, String teacherId,
                          String roomId) {
        if (!end.isAfter(start)) {
            throw new AppException(ErrorCode.TIME_INVALID);
        }
        // Same locks as ScheduleRules, so a session and a class can't take the same hours at once either.
        rowLocks.lock(Teacher.class, teacherId);
        rowLocks.lock(Room.class, roomId);
        Slot slot = new Slot(date.getDayOfWeek().getValue() + 1, start, end);
        for (Session other : sessionRepository.findBusy(date, sessionId == null ? "" : sessionId, teacherId, roomId)) {
            if (slot.overlapsTime(other.getStartTime(), other.getEndTime())) {
                throw conflict(other.getTeacher().getId().equals(teacherId), other.getClazz().getName(),
                        other.getRoom().getName(), date, other.getStartTime(), other.getEndTime());
            }
        }
        // Weekly slots on that day whose session doesn't exist yet (beyond the generated weeks).
        for (Clazz clazz : classRepository.findOpenOverlapping("", date, date, teacherId, roomId)) {
            for (ClassSchedule s : clazz.getSchedules()) {
                if (s.getWeekday() != slot.weekday() || !slot.overlapsTime(s.getStartTime(), s.getEndTime())) {
                    continue;
                }
                if (sessionRepository.existsByClazzIdAndOriginDateAndOriginStartTime(clazz.getId(), date, s.getStartTime())) {
                    continue; // that session exists and was checked above (it may have been moved or cancelled)
                }
                throw conflict(clazz.getTeacher().getId().equals(teacherId), clazz.getName(), clazz.getRoom().getName(),
                        date, s.getStartTime(), s.getEndTime());
            }
        }
    }

    private static AppException conflict(boolean sameTeacher, String className, String roomName, LocalDate date,
                                         LocalTime start, LocalTime end) {
        String when = "%s %s–%s".formatted(Schedules.formatDate(date), start, end);
        if (sameTeacher) {
            return new AppException(ErrorCode.TEACHER_SCHEDULE_CONFLICT,
                    "Giáo viên đã dạy lớp \"%s\" vào %s.".formatted(className, when));
        }
        return new AppException(ErrorCode.ROOM_SCHEDULE_CONFLICT,
                "Phòng %s đã có lớp \"%s\" vào %s.".formatted(roomName, className, when));
    }

}
