package com.devteria.identity_service.repository;

import com.devteria.identity_service.entity.Teacher;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface TeacherRepository extends JpaRepository<Teacher, String>, JpaSpecificationExecutor<Teacher> {
    Optional<Teacher> findByUserId(String userId);

    @Query("select count(t) > 0 from Teacher t join t.subjects s where s.id = :subjectId")
    boolean existsBySubjectId(String subjectId);

    /** AD-11: accounts of teachers still working at the center. */
    @Query("""
            select t.user from Teacher t
            where t.status = com.devteria.identity_service.enums.TeacherStatus.ACTIVE
              and t.user.status = com.devteria.identity_service.enums.UserStatus.ACTIVE
            """)
    java.util.List<com.devteria.identity_service.entity.User> findActiveTeacherUsers();
}
