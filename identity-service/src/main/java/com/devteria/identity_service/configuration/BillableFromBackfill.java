package com.devteria.identity_service.configuration;

import com.devteria.identity_service.repository.EnrollmentRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Phase 4: enrollments from before fees existed get a fee start day, so they are billed (see the repository). */
@Slf4j
@Component
public class BillableFromBackfill implements ApplicationRunner {
    @Autowired
    EnrollmentRepository enrollmentRepository;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        int filled = enrollmentRepository.fillMissingBillableFrom();
        if (filled > 0) {
            log.info("Set billableFrom on {} enrollments made before phase 4", filled);
        }
    }
}
