package com.devteria.identity_service.repository;

import com.devteria.identity_service.entity.AccountStudent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface AccountStudentRepository extends JpaRepository<AccountStudent, Long> {
    boolean existsByUserIdAndStudentId(String userId, String studentId);

    Optional<AccountStudent> findByUserIdAndStudentId(String userId, String studentId);

    @Query("select a from AccountStudent a join fetch a.user where a.student.id = :studentId order by a.createdAt")
    List<AccountStudent> findByStudentId(String studentId);

    @Query("select a from AccountStudent a join fetch a.student s where a.user.id = :userId order by s.fullName")
    List<AccountStudent> findByUserId(String userId);
}
