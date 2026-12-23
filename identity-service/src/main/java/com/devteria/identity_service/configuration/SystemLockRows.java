package com.devteria.identity_service.configuration;

import com.devteria.identity_service.entity.SystemLock;
import jakarta.persistence.EntityManager;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** Adds the rows of system_locks that are missing, before anything else runs at startup. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class SystemLockRows implements ApplicationRunner {
    @Autowired
    EntityManager entityManager;

    @Autowired
    TransactionTemplate transactionTemplate;

    @Override
    public void run(ApplicationArguments args) {
        for (SystemLock.Name name : SystemLock.Name.values()) {
            try {
                transactionTemplate.executeWithoutResult(tx -> {
                    if (entityManager.find(SystemLock.class, name.name()) == null) {
                        entityManager.persist(new SystemLock(name.name()));
                    }
                });
            } catch (DataIntegrityViolationException e) {
                // Another instance starting at the same time has just added it.
            }
        }
    }
}
