package com.devteria.identity_service.dto.request;

import java.util.Map;

/**
 * A teacher stops working at the center (AD-04). replacements maps the id of each class the teacher
 * still teaches (not closed) to the id of the teacher who takes it over. Every such class needs one.
 */
public record TeacherDeactivationRequest(Map<String, String> replacements) {
}
