package com.devteria.identity_service.dto.response;

import com.devteria.identity_service.entity.School;

public record SchoolDTO(String id, String name) {
    public static SchoolDTO of(School school) {
        return new SchoolDTO(school.getId(), school.getName());
    }
}
