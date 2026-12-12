package com.devteria.identity_service.dto.response;

import com.devteria.identity_service.entity.Level;

public record LevelDTO(String id, String name) {
    public static LevelDTO of(Level level) {
        return new LevelDTO(level.getId(), level.getName());
    }
}
