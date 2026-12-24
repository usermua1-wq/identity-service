package com.devteria.finance_service.repository;

import com.devteria.finance_service.entity.FeePlan;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface FeePlanRepository extends JpaRepository<FeePlan, String> {
    List<FeePlan> findByClassIdOrderByEffectiveFromDesc(String classId);

    List<FeePlan> findByClassIdIn(Collection<String> classIds);

    boolean existsByClassIdAndEffectiveFrom(String classId, LocalDate effectiveFrom);
}
