package com.devteria.identity_service.dto.request;

public final class ContactPatterns {
    /** Vietnamese phone number: 0 or +84, then 9 or 10 digits. Empty is allowed (the field is optional). */
    public static final String PHONE = "^$|^(0|\\+84)\\d{9,10}$";

    private ContactPatterns() {
    }
}
