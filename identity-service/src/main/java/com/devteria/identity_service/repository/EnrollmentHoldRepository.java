package com.devteria.identity_service.repository;

import com.devteria.identity_service.entity.EnrollmentHold;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface EnrollmentHoldRepository extends JpaRepository<EnrollmentHold, String> {
    List<EnrollmentHold> findByEnrollmentIdIn(Collection<String> enrollmentIds);

    Optional<EnrollmentHold> findFirstByEnrollmentIdAndToDateIsNull(String enrollmentId);
}
