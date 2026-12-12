package com.devteria.identity_service.dto.response;

import com.devteria.identity_service.entity.Attendance;
import com.devteria.identity_service.enums.AttendanceStatus;

import java.time.LocalDate;
import java.time.LocalTime;

public record AttendanceRecordDTO(String sessionId, LocalDate date, LocalTime startTime, String className,
                                  AttendanceStatus status, String note) {
    public static AttendanceRecordDTO of(Attendance a) {
        return new AttendanceRecordDTO(a.getSession().getId(), a.getSession().getDate(), a.getSession().getStartTime(),
                a.getSession().getClazz().getName(), a.getStatus(), a.getNote());
    }
}
