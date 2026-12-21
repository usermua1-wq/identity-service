package com.devteria.identity_service.service;

import com.devteria.identity_service.dto.request.FeePlanRequest;
import com.devteria.identity_service.dto.response.FeePlanDTO;
import com.devteria.identity_service.entity.Clazz;
import com.devteria.identity_service.entity.FeePlan;
import com.devteria.identity_service.enums.AuditAction;
import com.devteria.identity_service.exception.AppException;
import com.devteria.identity_service.exception.ErrorCode;
import com.devteria.identity_service.repository.ClassRepository;
import com.devteria.identity_service.repository.FeePlanRepository;
import com.devteria.identity_service.service.AuditSnapshots.FeePlanSnapshot;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/** AD-10: a class's fee plans. A new price is a new plan from a date; plans already in effect stay as history. */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@PreAuthorize("hasRole('ADMIN')")
public class FeePlanService {
    FeePlanRepository feePlanRepository;
    ClassRepository classRepository;
    AuditService auditService;
    Clock clock;

    @Transactional(readOnly = true)
    public List<FeePlanDTO> getPlans(String classId) {
        findClass(classId);
        return feePlanRepository.findByClazzIdOrderByEffectiveFromDesc(classId).stream().map(FeePlanDTO::of).toList();
    }

    @Transactional
    public FeePlanDTO create(String classId, FeePlanRequest request) {
        Clazz clazz = findClass(classId);
        if (feePlanRepository.existsByClazzIdAndEffectiveFrom(classId, request.effectiveFrom())) {
            throw new AppException(ErrorCode.FEE_PLAN_EXISTED);
        }
        FeePlan plan = feePlanRepository.save(FeePlan.builder()
                .clazz(clazz)
                .type(request.type())
                .unitPrice(request.unitPrice())
                .effectiveFrom(request.effectiveFrom())
                .build());
        auditService.record(AuditAction.CREATE, AuditService.FEE_PLANS_TABLE, plan.getId(), null, FeePlanSnapshot.of(plan));
        return FeePlanDTO.of(plan);
    }

    /** Only a plan that hasn't started yet; one in effect may already be on invoices. */
    @Transactional
    public void delete(String classId, String planId) {
        FeePlan plan = feePlanRepository.findById(planId)
                .filter(p -> p.getClazz().getId().equals(classId))
                .orElseThrow(() -> new AppException(ErrorCode.FEE_PLAN_NOT_FOUND));
        if (!plan.getEffectiveFrom().isAfter(LocalDate.now(clock))) {
            throw new AppException(ErrorCode.FEE_PLAN_IN_USE);
        }
        feePlanRepository.delete(plan);
        auditService.record(AuditAction.DELETE, AuditService.FEE_PLANS_TABLE, planId, FeePlanSnapshot.of(plan), null);
    }

    private Clazz findClass(String id) {
        return classRepository.findById(id).orElseThrow(() -> new AppException(ErrorCode.CLASS_NOT_FOUND));
    }
}
