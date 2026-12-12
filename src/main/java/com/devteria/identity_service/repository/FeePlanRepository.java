package com.devteria.identity_service.repository;

import com.devteria.identity_service.entity.FeePlan;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface FeePlanRepository extends JpaRepository<FeePlan, String> {
    List<FeePlan> findByClazzIdOrderByEffectiveFromDesc(String classId);

    List<FeePlan> findByClazzIdIn(Collection<String> classIds);

    boolean existsByClazzIdAndEffectiveFrom(String classId, LocalDate effectiveFrom);
}
