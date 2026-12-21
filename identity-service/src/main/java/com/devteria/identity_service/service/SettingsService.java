package com.devteria.identity_service.service;

import com.devteria.identity_service.configuration.AppFeeProperties;
import com.devteria.identity_service.configuration.AppLearningProperties;
import com.devteria.identity_service.configuration.AppSessionProperties;
import com.devteria.identity_service.dto.request.SettingsRequest;
import com.devteria.identity_service.dto.response.SettingDTO;
import com.devteria.identity_service.entity.AppSetting;
import com.devteria.identity_service.entity.User;
import com.devteria.identity_service.enums.AuditAction;
import com.devteria.identity_service.enums.SettingKey;
import com.devteria.identity_service.exception.AppException;
import com.devteria.identity_service.exception.ErrorCode;
import com.devteria.identity_service.repository.AppSettingRepository;
import com.devteria.identity_service.security.CurrentUserProvider;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * AD-13: business parameters. Reading is open to the services (no role check); changing is for the Admin, audited,
 * and takes effect on the next use without a restart. Defaults come from app.sessions, app.fees and app.learning.
 */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class SettingsService {
    AppSettingRepository repository;
    AppSessionProperties sessionProperties;
    AppFeeProperties feeProperties;
    AppLearningProperties learningProperties;
    CurrentUserProvider currentUserProvider;
    AuditService auditService;
    Clock clock;

    public int get(SettingKey key) {
        return repository.findById(key).map(AppSetting::getValue).orElseGet(() -> defaultOf(key));
    }

    public Duration absenceNoticeLead() {
        return Duration.ofMinutes(get(SettingKey.ABSENCE_NOTICE_LEAD_MINUTES));
    }

    public Duration attendanceEditWindow() {
        return Duration.ofHours(get(SettingKey.ATTENDANCE_EDIT_HOURS));
    }

    public int defaultOf(SettingKey key) {
        return switch (key) {
            case ABSENCE_NOTICE_LEAD_MINUTES -> (int) sessionProperties.absenceNoticeLead().toMinutes();
            case MAX_MAKEUPS_PER_MONTH -> sessionProperties.maxMakeupsPerMonth();
            case ATTENDANCE_EDIT_HOURS -> (int) sessionProperties.attendanceEditWindow().toHours();
            case INVOICE_DAY -> feeProperties.invoiceDay();
            case INVOICE_DUE_DAYS -> feeProperties.dueDays();
            case FEE_REMINDER_DAYS -> feeProperties.reminderDays();
            case LOW_SCORE_PERCENT -> learningProperties.lowScorePercent();
            case FREQUENT_ABSENCES -> learningProperties.frequentAbsences();
        };
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public List<SettingDTO> getAll() {
        Map<SettingKey, AppSetting> stored = new java.util.EnumMap<>(SettingKey.class);
        repository.findAll().forEach(s -> stored.put(s.getKey(), s));
        return Arrays.stream(SettingKey.values()).map(k -> {
            AppSetting s = stored.get(k);
            int def = defaultOf(k);
            return new SettingDTO(k, s != null ? s.getValue() : def, def, k.min(), k.max(), s != null,
                    s != null ? s.getUpdatedAt() : null, s != null ? s.getUpdatedBy() : null);
        }).toList();
    }

    /** Checks every value first, so either all change or none. */
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public List<SettingDTO> update(SettingsRequest request) {
        request.values().forEach((key, value) -> {
            if (value != null && (value < key.min() || value > key.max())) {
                throw new AppException(ErrorCode.SETTING_INVALID,
                        "Giá trị của " + key.name() + " phải từ " + key.min() + " đến " + key.max());
            }
        });
        User me = currentUserProvider.getCurrentUser();
        request.values().forEach((key, value) -> {
            int before = get(key);
            if (value == null) {
                repository.findById(key).ifPresent(repository::delete);
            } else {
                repository.save(AppSetting.builder().key(key).value(value).updatedAt(clock.instant())
                        .updatedBy(me.getUsername()).build());
            }
            int after = value == null ? defaultOf(key) : value;
            if (before != after) {
                auditService.record(AuditAction.UPDATE, AuditService.APP_SETTINGS_TABLE, key.name(),
                        Map.of("value", before), Map.of("value", after));
            }
        });
        return getAll();
    }
}
