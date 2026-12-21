package com.devteria.identity_service.dto.response;

import com.devteria.identity_service.entity.Clazz;
import com.devteria.identity_service.entity.Enrollment;
import com.devteria.identity_service.enums.ClassStatus;
import com.devteria.identity_service.enums.EnrollmentStatus;

import java.time.LocalDate;
import java.util.List;

/** PH-03: a class the student is in, with the teacher's name only. */
public record StudentClassDTO(String enrollmentId, String classId, String className, String subjectName,
                              String levelName, String teacherName, String roomName, LocalDate startDate,
                              LocalDate endDate, ClassStatus classStatus, EnrollmentStatus status,
                              LocalDate joinedAt, List<ScheduleSlotDTO> schedules) {
    public static StudentClassDTO of(Enrollment e, LocalDate today) {
        Clazz c = e.getClazz();
        return new StudentClassDTO(e.getId(), c.getId(), c.getName(), c.getSubject().getName(),
                c.getLevel().getName(), TeacherBriefDTO.of(c.getTeacher()).fullName(), c.getRoom().getName(),
                c.getStartDate(), c.getEndDate(), c.statusOn(today), e.getStatus(), e.getJoinedAt(),
                c.getSchedules().stream().map(ScheduleSlotDTO::of).toList());
    }
}
