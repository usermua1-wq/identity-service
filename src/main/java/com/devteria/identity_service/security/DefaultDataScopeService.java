package com.devteria.identity_service.security;

import com.devteria.identity_service.entity.User;
import com.devteria.identity_service.exception.AppException;
import com.devteria.identity_service.exception.ErrorCode;
import com.devteria.identity_service.repository.AccountStudentRepository;
import com.devteria.identity_service.repository.ClassRepository;
import com.devteria.identity_service.repository.EnrollmentRepository;
import com.devteria.identity_service.service.ScheduleRules;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Data scope (spec 00-context.md, phase 2):
 * ADMIN sees everything; a TEACHER sees the classes whose teacher they are and the students currently in them;
 * a FAMILY account sees the students linked to it (AccountStudent) and the classes those students are in.
 * An unknown id is treated like someone else's: 403, so ids can't be probed.
 */
@Service
@RequiredArgsConstructor
public class DefaultDataScopeService implements DataScopeService {
    private final CurrentUserProvider currentUserProvider;
    private final ClassRepository classRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final AccountStudentRepository accountStudentRepository;

    @Override
    public void checkClassAccess(String classId) {
        User user = currentUserProvider.getCurrentUser();
        boolean allowed = switch (user.getRole()) {
            case ADMIN -> true;
            case TEACHER -> classRepository.existsByIdAndTeacherUserId(classId, user.getId());
            case FAMILY -> enrollmentRepository.existsForFamily(classId, user.getId());
        };
        deny(allowed);
    }

    @Override
    public void checkStudentAccess(String studentId) {
        User user = currentUserProvider.getCurrentUser();
        boolean allowed = switch (user.getRole()) {
            case ADMIN -> true;
            case TEACHER -> enrollmentRepository.existsByStudentIdAndClazzTeacherUserIdAndStatusIn(studentId,
                    user.getId(), ScheduleRules.CURRENT);
            case FAMILY -> accountStudentRepository.existsByUserIdAndStudentId(user.getId(), studentId);
        };
        deny(allowed);
    }

    private static void deny(boolean allowed) {
        if (!allowed) {
            throw new AppException(ErrorCode.UNAUTHORIZED);
        }
    }
}
