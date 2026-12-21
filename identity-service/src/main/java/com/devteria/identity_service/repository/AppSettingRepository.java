package com.devteria.identity_service.repository;

import com.devteria.identity_service.entity.AppSetting;
import com.devteria.identity_service.enums.SettingKey;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppSettingRepository extends JpaRepository<AppSetting, SettingKey> {
}
