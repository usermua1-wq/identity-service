package com.devteria.identity_service.dto.response;

import com.devteria.identity_service.entity.Clazz;
import com.devteria.identity_service.entity.Enrollment;
import com.devteria.identity_service.entity.Student;
import com.devteria.identity_service.enums.EnrollmentStatus;

import java.time.LocalDate;

/** AD-08, for the Admin (has the discount, which teachers must not see). */
public record EnrollmentDTO(String id, String studentId, String studentCode, String studentName, String classId,
                            String className, LocalDate joinedAt, LocalDate leftAt, EnrollmentStatus status,
                            int discountPercent, com.devteria.identity_service.enums.DiscountReason discountReason,
                            LocalDate billableFrom, String transferredFromId) {
    public static EnrollmentDTO of(Enrollment e) {
        Student s = e.getStudent();
        Clazz c = e.getClazz();
        return new EnrollmentDTO(e.getId(), s.getId(), s.getCode(), s.getFullName(), c.getId(), c.getName(),
                e.getJoinedAt(), e.getLeftAt(), e.getStatus(), e.getDiscountPercent(), e.getDiscountReason(), e.getBillableFrom(),
                e.getTransferredFromId());
    }
}
