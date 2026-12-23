package com.devteria.identity_service.service;

import com.devteria.identity_service.entity.SystemLock;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;

/**
 * Row locks (SELECT ... FOR UPDATE) for "check, then write" rules: free seats, free teacher and room, money left on an
 * invoice. Whoever locks second waits until the first transaction ends, then reads its result, so both can't pass the
 * same check. This relies on READ COMMITTED (see spring.datasource.hikari in application.yaml).
 * <p>
 * Lock first, then check, then change: locking reloads the entity, so unsaved changes on it would be lost.
 * To avoid deadlocks, lock in this order: system, registration, student, class, session, teacher, room; and for
 * invoices the newer one before the older. If a deadlock or a long wait still happens, the database ends one
 * transaction and the user gets error 1104 (try again).
 */
@Component
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@Transactional(propagation = Propagation.MANDATORY)
public class RowLocks {
    EntityManager entityManager;

    /** The locked, up-to-date entity, or empty when there is none with that id. */
    public <T> Optional<T> lock(Class<T> type, String id) {
        T entity = id == null ? null : entityManager.find(type, id);
        if (entity != null) {
            refresh(entity);
        }
        return Optional.ofNullable(entity);
    }

    /** Locks rows of one table, always in id order. */
    public void lockAll(Class<?> type, Collection<String> ids) {
        new TreeSet<>(ids).forEach(id -> lock(type, id));
    }

    /** Locks an entity that is already loaded and reloads it. */
    public void refresh(Object entity) {
        entityManager.refresh(entity, LockModeType.PESSIMISTIC_WRITE);
    }

    /** Lets only one transaction at a time do this kind of work, until it ends. */
    public void system(SystemLock.Name name) {
        List<SystemLock> rows = entityManager
                .createQuery("select l from SystemLock l where l.name = :name", SystemLock.class)
                .setParameter("name", name.name())
                .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                .getResultList();
        if (rows.isEmpty()) {
            throw new IllegalStateException("system_locks has no row " + name + " (SystemLockRows adds it at startup)");
        }
    }
}
