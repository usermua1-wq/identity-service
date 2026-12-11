package com.devteria.identity_service.dto.response;

import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;

/** A page of results. page is 0-based. */
public record PageDTO<T>(List<T> items, int page, int size, long totalElements, int totalPages) {
    public static <E, T> PageDTO<T> of(Page<E> page, Function<E, T> mapper) {
        return new PageDTO<>(page.getContent().stream().map(mapper).toList(),
                page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    }
}
