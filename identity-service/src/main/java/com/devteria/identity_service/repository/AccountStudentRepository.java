package com.devteria.identity_service.repository;

import com.devteria.identity_service.entity.AccountStudent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import com.devteria.identity_service.entity.User;
import com.devteria.identity_service.enums.EnrollmentStatus;

import java.util.Collection;
import java.util.Optional;

public interface AccountStudentRepository extends JpaRepository<AccountStudent, Long> {
    boolean existsByUserIdAndStudentId(String userId, String studentId);

    boolean existsByStudentId(String studentId);

    Optional<AccountStudent> findByUserIdAndStudentId(String userId, String studentId);

    @Query("select a from AccountStudent a join fetch a.user where a.student.id = :studentId order by a.createdAt")
    List<AccountStudent> findByStudentId(String studentId);

    @Query("select a from AccountStudent a join fetch a.student s where a.user.id = :userId order by s.fullName")
    List<AccountStudent> findByUserId(String userId);

    /** AD-11: active family accounts of students with a current enrollment in these classes. */
    @Query("""
            select distinct a.user from AccountStudent a, Enrollment e
            where e.student = a.student and e.status in :statuses and e.clazz.id in :classIds
              and a.user.status = com.devteria.identity_service.enums.UserStatus.ACTIVE
            """)
    List<User> findFamiliesInClasses(Collection<EnrollmentStatus> statuses, Collection<String> classIds);

    /** AD-11: active family accounts of students with a current enrollment in any class. */
    @Query("""
            select distinct a.user from AccountStudent a, Enrollment e
            where e.student = a.student and e.status in :statuses
              and a.user.status = com.devteria.identity_service.enums.UserStatus.ACTIVE
            """)
    List<User> findFamiliesOfCurrentStudents(Collection<EnrollmentStatus> statuses);

    /** AD-11 "còn nợ": active family accounts of these students, whether or not they still study here. */
    @Query("""
            select distinct a.user from AccountStudent a
            where a.student.id in :studentIds and a.user.status = com.devteria.identity_service.enums.UserStatus.ACTIVE
            """)
    List<User> findFamiliesOfStudents(Collection<String> studentIds);

    /** BR-15: is this family linked to a student currently in one of these classes? */
    @Query("""
            select count(a) > 0 from AccountStudent a, Enrollment e
            where e.student = a.student and a.user.id = :userId and e.status in :statuses and e.clazz.id in :classIds
            """)
    boolean familyHasStudentIn(String userId, Collection<EnrollmentStatus> statuses, Collection<String> classIds);
}
