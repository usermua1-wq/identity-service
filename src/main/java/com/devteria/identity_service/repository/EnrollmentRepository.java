package com.devteria.identity_service.repository;

import com.devteria.identity_service.entity.Enrollment;
import com.devteria.identity_service.enums.EnrollmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;

public interface EnrollmentRepository extends JpaRepository<Enrollment, String> {
    long countByClazzIdAndStatusIn(String classId, Collection<EnrollmentStatus> statuses);

    boolean existsByStudentIdAndClazzIdAndStatusIn(String studentId, String classId,
                                                   Collection<EnrollmentStatus> statuses);

    boolean existsByStudentIdAndStatusIn(String studentId, Collection<EnrollmentStatus> statuses);

    @Query("""
            select e from Enrollment e join fetch e.clazz c
            where e.student.id = :studentId and e.status in :statuses and c.closed = false
            """)
    List<Enrollment> findOpenByStudentId(String studentId, Collection<EnrollmentStatus> statuses);

    @Query("""
            select e from Enrollment e join fetch e.student s
            where e.clazz.id = :classId and e.status in :statuses
            order by s.fullName
            """)
    List<Enrollment> findByClassId(String classId, Collection<EnrollmentStatus> statuses);

    @Query("""
            select e from Enrollment e join fetch e.clazz c
            where e.student.id = :studentId
            order by e.joinedAt desc, e.createdAt desc
            """)
    List<Enrollment> findAllByStudentId(String studentId);

    @Query("""
            select e from Enrollment e join fetch e.clazz c
            where e.student.id = :studentId and e.status in :statuses
            order by c.startDate
            """)
    List<Enrollment> findByStudentId(String studentId, Collection<EnrollmentStatus> statuses);

    /** A FAMILY account may see a class one of its students is (or was) in. */
    @Query("""
            select count(e) > 0 from Enrollment e, AccountStudent a
            where a.student = e.student and a.user.id = :userId and e.clazz.id = :classId
            """)
    boolean existsForFamily(String classId, String userId);

    /** A teacher may see a student who is in one of the teacher's classes (including on hold). */
    boolean existsByStudentIdAndClazzTeacherUserIdAndStatusIn(String studentId, String userId,
                                                              Collection<EnrollmentStatus> statuses);

    /**
     * Phase 4 billing: enrollments that could be charged in [from, to]: fees started (not only a trial), joined by
     * the end, not left before the start.
     */
    @Query("""
            select e from Enrollment e join fetch e.student join fetch e.clazz
            where e.billableFrom is not null and e.billableFrom <= :to and e.joinedAt <= :to
              and (e.leftAt is null or e.leftAt >= :from)
            """)
    List<Enrollment> findBillable(java.time.LocalDate from, java.time.LocalDate to);

    /**
     * Enrollments made before phase 4 have no billableFrom. An ACTIVE one without it can only be such an old row
     * (new code always sets it), so its fees start on its join day.
     */
    @org.springframework.data.jpa.repository.Modifying
    @Query("""
            update Enrollment e set e.billableFrom = e.joinedAt
            where e.billableFrom is null and e.status = com.devteria.identity_service.enums.EnrollmentStatus.ACTIVE
            """)
    int fillMissingBillableFrom();

    /** AD-12: every enrollment with its student and class, for the new / left students report. */
    @Query("select e from Enrollment e join fetch e.student join fetch e.clazz")
    List<Enrollment> findAllWithStudentAndClass();
}
