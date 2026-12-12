package com.devteria.identity_service.dto.request;

import com.devteria.identity_service.enums.SettingKey;
import jakarta.validation.constraints.NotEmpty;

import java.util.Map;

/** AD-13: new values by key; a null value goes back to the default. */
public record SettingsRequest(
        @NotEmpty(message = "FIELD_REQUIRED")
        Map<SettingKey, Integer> values) {
}
