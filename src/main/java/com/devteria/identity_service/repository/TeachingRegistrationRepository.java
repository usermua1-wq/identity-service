package com.devteria.identity_service.repository;

import com.devteria.identity_service.entity.TeachingRegistration;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface TeachingRegistrationRepository extends JpaRepository<TeachingRegistration, String> {
    @Query("select r from TeachingRegistration r join fetch r.teacher t join fetch t.user join fetch r.level "
            + "join fetch r.subject left join fetch r.clazz order by r.startDate, r.startTime")
    List<TeachingRegistration> findAllWithDetails();

    /** The teacher's registrations whose dates meet [from, to], other than the one given. */
    @Query("select r from TeachingRegistration r where r.teacher.id = :teacherId and r.id <> :exceptId "
            + "and r.startDate <= :to and r.endDate >= :from")
    List<TeachingRegistration> findOverlapping(String teacherId, String exceptId, LocalDate from, LocalDate to);

    Optional<TeachingRegistration> findByClazzId(String classId);
}
