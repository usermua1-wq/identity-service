package com.devteria.finance_service.dto.response;

import com.devteria.finance_service.entity.FeePlan;
import com.devteria.finance_service.enums.FeeType;

import java.time.LocalDate;

public record FeePlanDTO(String id, String classId, FeeType type, long unitPrice, LocalDate effectiveFrom) {
    public static FeePlanDTO of(FeePlan p) {
        return new FeePlanDTO(p.getId(), p.getClassId(), p.getType(), p.getUnitPrice(), p.getEffectiveFrom());
    }
}
