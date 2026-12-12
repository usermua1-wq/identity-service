package com.devteria.identity_service.repository;

import com.devteria.identity_service.entity.AbsenceNotice;
import com.devteria.identity_service.enums.AbsenceStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;

public interface AbsenceNoticeRepository extends JpaRepository<AbsenceNotice, String>,
        JpaSpecificationExecutor<AbsenceNotice> {
    List<AbsenceNotice> findBySessionIdAndStatus(String sessionId, AbsenceStatus status);

    @Query("select n from AbsenceNotice n join fetch n.student where n.makeupSession.id = :sessionId and n.status = :status")
    List<AbsenceNotice> findByMakeupSessionId(String sessionId, AbsenceStatus status);

    boolean existsByStudentIdAndSessionIdAndStatus(String studentId, String sessionId, AbsenceStatus status);

    boolean existsBySessionId(String sessionId);

    @Query("""
            select n from AbsenceNotice n join fetch n.session s
            where n.student.id = :studentId order by s.date desc, s.startTime desc
            """)
    List<AbsenceNotice> findByStudentId(String studentId);

    /** BR-07: makeups already given to the student for missed sessions of the class in [from, to]. */
    @Query("""
            select count(n) from AbsenceNotice n
            where n.student.id = :studentId and n.session.clazz.id = :classId and n.makeupSession is not null
              and n.status = com.devteria.identity_service.enums.AbsenceStatus.ACTIVE
              and n.session.date between :from and :to and n.id <> :excludeId
            """)
    long countMakeups(String studentId, String classId, LocalDate from, LocalDate to, String excludeId);

    /** Makeups the student attends as a guest in [from, to]. */
    @Query("""
            select n from AbsenceNotice n join fetch n.makeupSession m
            where n.student.id = :studentId and n.status = com.devteria.identity_service.enums.AbsenceStatus.ACTIVE
              and m.date between :from and :to
            """)
    List<AbsenceNotice> findMakeupsForStudent(String studentId, LocalDate from, LocalDate to);
}
