package com.devteria.identity_service.service;

import com.devteria.identity_service.dto.internal.BillingData;
import com.devteria.identity_service.dto.response.AuditLogDTO;
import com.devteria.identity_service.dto.response.PageDTO;
import com.devteria.identity_service.entity.AuditLog;
import com.devteria.identity_service.entity.User;
import com.devteria.identity_service.enums.AuditAction;
import com.devteria.identity_service.repository.AuditLogRepository;
import com.devteria.identity_service.repository.UserRepository;
import com.devteria.identity_service.security.CurrentUserProvider;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.criteria.Predicate;
import jakarta.servlet.http.HttpServletRequest;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** AD-13: writes and reads the audit log. Services call record() in the same transaction as the change. */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AuditService {
    public static final String USERS_TABLE = "users";
    public static final String SUBJECTS_TABLE = "subjects";
    public static final String LEVELS_TABLE = "levels";
    public static final String SCHOOLS_TABLE = "schools";
    public static final String ROOMS_TABLE = "rooms";
    public static final String TEACHERS_TABLE = "teachers";
    public static final String STUDENTS_TABLE = "students";
    public static final String ACCOUNT_STUDENTS_TABLE = "account_students";
    public static final String CLASSES_TABLE = "classes";
    public static final String TEACHING_REGISTRATIONS_TABLE = "teaching_registrations";
    public static final String ENROLLMENTS_TABLE = "enrollments";
    public static final String SESSIONS_TABLE = "sessions";
    public static final String ATTENDANCES_TABLE = "attendances";
    public static final String ABSENCE_NOTICES_TABLE = "absence_notices";
    public static final String COMMENTS_TABLE = "comments";
    public static final String HOMEWORK_TABLE = "homework";
    public static final String HOMEWORK_RESULTS_TABLE = "homework_results";
    public static final String CLASS_TESTS_TABLE = "class_tests";
    public static final String TEST_SCORES_TABLE = "test_scores";
    public static final String APP_SETTINGS_TABLE = "app_settings";
    public static final String ANNOUNCEMENTS_TABLE = "announcements";

    AuditLogRepository auditLogRepository;
    UserRepository userRepository;
    CurrentUserProvider currentUserProvider;
    ObjectMapper objectMapper;
    Clock clock;

    /**
     * Records a change made by the logged-in user (or by the system when nobody is logged in).
     * oldValue is null for a create, newValue is null for a delete.
     */
    @Transactional
    public void record(AuditAction action, String tableName, String recordId, Object oldValue, Object newValue) {
        String actorId = currentUserProvider.findCurrentUser().map(User::getId).orElse(null);
        auditLogRepository.save(AuditLog.builder()
                .userId(actorId)
                .action(action.name())
                .tableName(tableName)
                .recordId(recordId)
                .oldValue(toJson(oldValue))
                .newValue(toJson(newValue))
                .ip(currentIp())
                .createdAt(clock.instant())
                .build());
    }

    /** A change made in finance-service, as it reports it (BillingEventService); who and when come from there. */
    @Transactional
    public void recordFor(BillingData.Audit a) {
        auditLogRepository.save(AuditLog.builder()
                .userId(a.userId())
                .action(a.action().name())
                .tableName(a.tableName())
                .recordId(a.recordId())
                .oldValue(a.oldValue())
                .newValue(a.newValue())
                .ip(a.ip())
                .createdAt(a.at())
                .build());
    }

    /**
     * @param from first day included, or null
     * @param to   last day included, or null
     */
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public PageDTO<AuditLogDTO> search(String userId, String tableName, LocalDate from, LocalDate to,
                                       Pageable pageable) {
        Specification<AuditLog> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (userId != null && !userId.isBlank()) {
                predicates.add(cb.equal(root.get("userId"), userId));
            }
            if (tableName != null && !tableName.isBlank()) {
                predicates.add(cb.equal(root.get("tableName"), tableName));
            }
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"),
                        from.atStartOfDay(clock.getZone()).toInstant()));
            }
            if (to != null) {
                predicates.add(cb.lessThan(root.get("createdAt"),
                        to.plusDays(1).atStartOfDay(clock.getZone()).toInstant()));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        Page<AuditLog> page = auditLogRepository.findAll(spec, pageable);

        Set<String> actorIds = page.getContent().stream()
                .map(AuditLog::getUserId)
                .filter(id -> id != null)
                .collect(Collectors.toSet());
        Map<String, String> usernames = userRepository.findAllById(actorIds).stream()
                .collect(Collectors.toMap(User::getId, User::getUsername));

        return PageDTO.of(page, toDTO(usernames));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public List<String> tableNames() {
        return auditLogRepository.findDistinctTableNames();
    }

    private static Function<AuditLog, AuditLogDTO> toDTO(Map<String, String> usernames) {
        return log -> AuditLogDTO.builder()
                .id(log.getId())
                .userId(log.getUserId())
                .username(log.getUserId() == null ? null : usernames.get(log.getUserId()))
                .action(log.getAction())
                .tableName(log.getTableName())
                .recordId(log.getRecordId())
                .oldValue(log.getOldValue())
                .newValue(log.getNewValue())
                .ip(log.getIp())
                .createdAt(log.getCreatedAt())
                .build();
    }

    private String toJson(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Can't write audit value as JSON", e);
        }
    }

    private static String currentIp() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            HttpServletRequest request = attributes.getRequest();
            return request.getRemoteAddr();
        }
        return null;
    }
}
