package com.devteria.identity_service.dto.response;

import com.devteria.identity_service.enums.SettingKey;

import java.time.Instant;

/** AD-13: one parameter: its current value, the default from application.yaml and the allowed range. */
public record SettingDTO(SettingKey key, int value, int defaultValue, int min, int max, boolean changed,
                         Instant updatedAt, String updatedBy) {
}
