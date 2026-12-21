package com.devteria.identity_service.controller;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

final class Pages {
    static final int MAX_PAGE_SIZE = 100;

    private Pages() {
    }

    /** page is 0-based; size is kept between 1 and 100. */
    static Pageable of(int page, int size, Sort sort) {
        return PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE), sort);
    }
}
