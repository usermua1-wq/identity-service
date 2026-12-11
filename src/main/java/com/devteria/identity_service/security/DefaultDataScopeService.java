package com.devteria.identity_service.security;

import com.devteria.identity_service.enums.Role;
import com.devteria.identity_service.exception.AppException;
import com.devteria.identity_service.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Phase 1 version: no class assignments or AccountStudent links exist yet, so only ADMIN passes.
 * Phase 2 replaces the TEACHER and FAMILY branches with real lookups.
 */
@Service
@RequiredArgsConstructor
public class DefaultDataScopeService implements DataScopeService {
    private final CurrentUserProvider currentUserProvider;

    @Override
    public void checkClassAccess(String classId) {
        requireAdmin();
    }

    @Override
    public void checkStudentAccess(String studentId) {
        requireAdmin();
    }

    private void requireAdmin() {
        if (currentUserProvider.getCurrentUser().getRole() != Role.ADMIN) {
            throw new AppException(ErrorCode.UNAUTHORIZED);
        }
    }
}
