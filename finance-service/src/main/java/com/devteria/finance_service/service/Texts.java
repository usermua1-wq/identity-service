package com.devteria.finance_service.service;

public final class Texts {
    private Texts() {
    }

    /** Trims the value; an empty result becomes null. */
    public static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
