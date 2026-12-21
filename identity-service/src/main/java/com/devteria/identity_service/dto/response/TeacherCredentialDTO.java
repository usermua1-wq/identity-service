package com.devteria.identity_service.dto.response;

/** Returned once when a teacher is created: the new account's temporary password. */
public record TeacherCredentialDTO(TeacherDTO teacher, String temporaryPassword) {
}
