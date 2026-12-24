package com.devteria.finance_service.service;

import com.devteria.finance_service.dto.request.FeePlanRequest;
import com.devteria.finance_service.dto.response.FeePlanDTO;
import com.devteria.finance_service.entity.FeePlan;
import com.devteria.finance_service.exception.AppException;
import com.devteria.finance_service.exception.ErrorCode;
import com.devteria.finance_service.identity.IdentityClient;
import com.devteria.finance_service.outbox.Outbox;
import com.devteria.finance_service.repository.FeePlanRepository;
import com.devteria.finance_service.service.Snapshots.FeePlanSnapshot;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/** AD-10: a class's fee plans. A new price is a new plan from a date; plans already in effect stay as history. */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class FeePlanService {
    FeePlanRepository feePlanRepository;
    IdentityClient identity;
    Outbox outbox;
    TransactionTemplate transaction;
    Clock clock;

    public List<FeePlanDTO> getPlans(String classId) {
        identity.directory().requireClass(classId);
        return feePlanRepository.findByClassIdOrderByEffectiveFromDesc(classId).stream().map(FeePlanDTO::of).toList();
    }

    public FeePlanDTO create(String classId, FeePlanRequest request) {
        identity.directory().requireClass(classId);
        return transaction.execute(tx -> {
            if (feePlanRepository.existsByClassIdAndEffectiveFrom(classId, request.effectiveFrom())) {
                throw new AppException(ErrorCode.FEE_PLAN_EXISTED);
            }
            FeePlan plan = feePlanRepository.save(FeePlan.builder()
                    .classId(classId)
                    .type(request.type())
                    .unitPrice(request.unitPrice())
                    .effectiveFrom(request.effectiveFrom())
                    .build());
            outbox.audit(Outbox.Action.CREATE, Outbox.FEE_PLANS_TABLE, plan.getId(), null, FeePlanSnapshot.of(plan));
            return FeePlanDTO.of(plan);
        });
    }

    /** Only a plan that hasn't started yet; one in effect may already be on invoices. */
    public void delete(String classId, String planId) {
        transaction.executeWithoutResult(tx -> {
            FeePlan plan = feePlanRepository.findById(planId)
                    .filter(p -> p.getClassId().equals(classId))
                    .orElseThrow(() -> new AppException(ErrorCode.FEE_PLAN_NOT_FOUND));
            if (!plan.getEffectiveFrom().isAfter(LocalDate.now(clock))) {
                throw new AppException(ErrorCode.FEE_PLAN_IN_USE);
            }
            feePlanRepository.delete(plan);
            outbox.audit(Outbox.Action.DELETE, Outbox.FEE_PLANS_TABLE, planId, FeePlanSnapshot.of(plan), null);
        });
    }
}
