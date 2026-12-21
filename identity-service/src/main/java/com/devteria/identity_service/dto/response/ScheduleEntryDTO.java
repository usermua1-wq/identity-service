package com.devteria.identity_service.dto.response;

import com.devteria.identity_service.entity.ClassSchedule;
import com.devteria.identity_service.entity.Clazz;
import com.devteria.identity_service.enums.ClassStatus;

import java.time.LocalDate;
import java.time.LocalTime;

/** One weekly slot of an open class, for the timetable by room or by teacher. */
public record ScheduleEntryDTO(String classId, String className, String subjectName, String teacherId,
                               String teacherName, String roomId, String roomName, LocalDate startDate,
                               LocalDate endDate, ClassStatus status, int weekday, LocalTime startTime,
                               LocalTime endTime) {
    public static ScheduleEntryDTO of(Clazz c, ClassSchedule s, LocalDate today) {
        TeacherBriefDTO teacher = TeacherBriefDTO.of(c.getTeacher());
        return new ScheduleEntryDTO(c.getId(), c.getName(), c.getSubject().getName(), teacher.id(),
                teacher.fullName(), c.getRoom().getId(), c.getRoom().getName(), c.getStartDate(), c.getEndDate(),
                c.statusOn(today), s.getWeekday(), s.getStartTime(), s.getEndTime());
    }
}
