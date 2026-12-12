package com.devteria.identity_service.dto.response;

import com.devteria.identity_service.entity.Session;
import com.devteria.identity_service.enums.SessionStatus;
import com.devteria.identity_service.enums.SessionType;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * A session as every role sees it. substitute: taught by someone other than the class's teacher.
 * moved: a REGULAR session whose date or time differs from the slot it was generated from (originDate, originStartTime).
 */
public record SessionDTO(String id, String classId, String className, String subjectName, LocalDate date,
                         LocalTime startTime, LocalTime endTime, String roomId, String roomName, String teacherId,
                         String teacherName, String classTeacherName, boolean substitute, SessionType type,
                         SessionStatus status, boolean wholeClass, boolean moved, LocalDate originDate,
                         LocalTime originStartTime, String content, String note) {
    public static SessionDTO of(Session s) {
        TeacherBriefDTO teacher = TeacherBriefDTO.of(s.getTeacher());
        TeacherBriefDTO classTeacher = TeacherBriefDTO.of(s.getClazz().getTeacher());
        return new SessionDTO(s.getId(), s.getClazz().getId(), s.getClazz().getName(),
                s.getClazz().getSubject().getName(), s.getDate(), s.getStartTime(), s.getEndTime(), s.getRoom().getId(),
                s.getRoom().getName(), teacher.id(), teacher.fullName(), classTeacher.fullName(),
                !teacher.id().equals(classTeacher.id()), s.getType(), s.getStatus(), s.isWholeClass(), s.isMoved(),
                s.getOriginDate(), s.getOriginStartTime(), s.getContent(), s.getNote());
    }
}
