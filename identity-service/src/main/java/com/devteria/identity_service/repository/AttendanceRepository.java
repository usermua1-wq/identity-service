package com.devteria.identity_service.repository;

import com.devteria.identity_service.entity.Attendance;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface AttendanceRepository extends JpaRepository<Attendance, String> {
    @Query("select a from Attendance a join fetch a.student where a.session.id = :sessionId")
    List<Attendance> findBySessionId(String sessionId);

    Optional<Attendance> findBySessionIdAndStudentId(String sessionId, String studentId);

    boolean existsBySessionId(String sessionId);

    @Query("""
            select a from Attendance a join fetch a.session s join fetch s.clazz
            where a.student.id = :studentId and s.date between :from and :to
            order by s.date, s.startTime
            """)
    List<Attendance> findByStudent(String studentId, LocalDate from, LocalDate to);

    /** AD-12: attendance rows in [from, to], optionally for one class. */
    @Query("""
            select a from Attendance a join fetch a.session s join fetch s.clazz c join fetch a.student
            where s.date between :from and :to and (:classId is null or c.id = :classId)
            """)
    List<Attendance> findForReport(LocalDate from, LocalDate to, String classId);
}
