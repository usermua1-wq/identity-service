package com.devteria.identity_service.dto.response;

import com.devteria.identity_service.entity.FeePlan;
import com.devteria.identity_service.enums.FeeType;

import java.time.LocalDate;

public record FeePlanDTO(String id, String classId, FeeType type, long unitPrice, LocalDate effectiveFrom) {
    public static FeePlanDTO of(FeePlan p) {
        return new FeePlanDTO(p.getId(), p.getClazz().getId(), p.getType(), p.getUnitPrice(), p.getEffectiveFrom());
    }
}
