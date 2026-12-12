package com.devteria.identity_service.entity;

import com.devteria.identity_service.enums.SettingKey;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.Instant;

/** AD-13: a parameter the Admin changed; keys without a row use the default from application.yaml. */
@Entity
@Table(name = "app_settings")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AppSetting {
    @Id
    @Enumerated(EnumType.STRING)
    @Column(name = "setting_key", length = 50)
    SettingKey key;

    @Column(name = "setting_value", nullable = false)
    int value;

    @Column(nullable = false)
    Instant updatedAt;

    String updatedBy;
}
