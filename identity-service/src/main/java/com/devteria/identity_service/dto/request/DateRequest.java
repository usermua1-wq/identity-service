package com.devteria.identity_service.dto.request;

import java.time.LocalDate;

/** An optional date for a status change; defaults to today. */
public record DateRequest(LocalDate date) {
}
