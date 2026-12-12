package com.devteria.identity_service.dto.request;

/**
 * Create a FAMILY account and link it to a student (AD-02). username defaults to the student's parent phone;
 * fullName defaults to the parent's name.
 */
public record FamilyAccountRequest(String username, String fullName) {
}
