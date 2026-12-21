package com.devteria.identity_service.dto.response;

import com.devteria.identity_service.entity.TeachingRegistration;
import com.devteria.identity_service.enums.RegistrationStatus;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record TeachingRegistrationDTO(String id, String teacherId, String teacherName, LevelDTO level,
                                      SubjectDTO subject, LocalTime startTime, LocalTime endTime,
                                      List<Integer> weekdays, LocalDate startDate, LocalDate endDate,
                                      RegistrationStatus status, String classId, String className) {
    public static TeachingRegistrationDTO of(TeachingRegistration r, LocalDate today) {
        var user = r.getTeacher().getUser();
        String name = user.getFullName() != null ? user.getFullName() : user.getUsername();
        RegistrationStatus status = r.getClazz() != null ? RegistrationStatus.USED
                : r.getEndDate().isBefore(today) ? RegistrationStatus.EXPIRED : RegistrationStatus.OPEN;
        return new TeachingRegistrationDTO(r.getId(), r.getTeacher().getId(), name, LevelDTO.of(r.getLevel()),
                SubjectDTO.of(r.getSubject()), r.getStartTime(), r.getEndTime(), List.copyOf(r.getWeekdays()),
                r.getStartDate(), r.getEndDate(), status,
                r.getClazz() == null ? null : r.getClazz().getId(),
                r.getClazz() == null ? null : r.getClazz().getName());
    }
}
