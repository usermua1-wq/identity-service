package com.devteria.identity_service.dto.response;

import com.devteria.identity_service.entity.Level;
import com.devteria.identity_service.enums.SubjectGrade;

public record LevelDTO(String id, String name, SubjectGrade grade) {
    public static LevelDTO of(Level level) {
        return new LevelDTO(level.getId(), level.getName(), level.getGrade());
    }
}
