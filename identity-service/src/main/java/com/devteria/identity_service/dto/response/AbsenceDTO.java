package com.devteria.identity_service.dto.response;

import com.devteria.identity_service.entity.AbsenceNotice;
import com.devteria.identity_service.enums.AbsenceStatus;

import java.time.Instant;

/** PH-06 / AD-09: a reported absence and its makeup session, if one is scheduled. */
public record AbsenceDTO(String id, String studentId, String studentCode, String studentName, SessionDTO session,
                         String reason, Instant createdAt, AbsenceStatus status, SessionDTO makeupSession) {
    public static AbsenceDTO of(AbsenceNotice n) {
        return new AbsenceDTO(n.getId(), n.getStudent().getId(), n.getStudent().getCode(), n.getStudent().getFullName(),
                SessionDTO.of(n.getSession()), n.getReason(), n.getCreatedAt(), n.getStatus(),
                n.getMakeupSession() == null ? null : SessionDTO.of(n.getMakeupSession()));
    }
}
