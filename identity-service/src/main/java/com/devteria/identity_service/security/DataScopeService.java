package com.devteria.identity_service.security;

/**
 * The second layer of access control in docs/spec/00-context.md: which records a user may see.
 * Every endpoint that returns class or student data calls one of these after the role check.
 * <p>
 * ADMIN sees everything. A TEACHER sees the classes they are assigned to and the students in them.
 * A FAMILY account sees the students linked to it (AccountStudent).
 * Phase 1 has no classes or students yet; phase 2 fills in the lookups.
 */
public interface DataScopeService {
    /** Throws AppException(UNAUTHORIZED) when the current user may not see the class. */
    void checkClassAccess(String classId);

    /** Throws AppException(UNAUTHORIZED) when the current user may not see the student. */
    void checkStudentAccess(String studentId);
}
