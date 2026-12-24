package com.devteria.log_service.dto;

import java.util.List;

/** Same shape as the identity service's PageDTO: page is 0-based. */
public record PageDTO<T>(List<T> items, int page, int size, long totalElements, int totalPages) {

    public static <T> PageDTO<T> of(List<T> items, int page, int size, long totalElements) {
        return new PageDTO<>(items, page, size, totalElements, (int) ((totalElements + size - 1) / size));
    }
}
