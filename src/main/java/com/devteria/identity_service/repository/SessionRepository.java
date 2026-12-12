package com.devteria.identity_service.repository;

import com.devteria.identity_service.entity.Session;
import com.devteria.identity_service.enums.SessionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public interface SessionRepository extends JpaRepository<Session, String>, JpaSpecificationExecutor<Session> {
    /** Sessions of a class between two dates, any status. */
    List<Session> findByClazzIdAndDateBetween(String classId, LocalDate from, LocalDate to);

    boolean existsByClazzIdAndOriginDateAndOriginStartTime(String classId, LocalDate originDate, LocalTime originStartTime);

    /** BR-04 for sessions: sessions that day, not cancelled, other than excludeId, with that teacher or room. */
    @Query("""
            select s from Session s
            where s.date = :date and s.status <> com.devteria.identity_service.enums.SessionStatus.CANCELLED
              and s.id <> :excludeId and (s.teacher.id = :teacherId or s.room.id = :roomId)
            """)
    List<Session> findBusy(LocalDate date, String excludeId, String teacherId, String roomId);

    @Query("select s from Session s where s.clazz.id = :classId and s.date >= :from and s.status = :status order by s.date")
    List<Session> findFromDate(String classId, LocalDate from, SessionStatus status);

    @Query("""
            select s from Session s
            where s.teacher.id = :teacherId and s.date >= :from
              and s.status = com.devteria.identity_service.enums.SessionStatus.SCHEDULED
            """)
    List<Session> findScheduledForTeacher(String teacherId, LocalDate from);

    /** AD-12: sessions each teacher actually taught (DONE) in [from, to]. Rows: teacher id, count. */
    @Query("""
            select s.teacher.id, count(s) from Session s
            where s.status = com.devteria.identity_service.enums.SessionStatus.DONE and s.date between :from and :to
            group by s.teacher.id
            """)
    List<Object[]> countDoneByTeacher(LocalDate from, LocalDate to);

    List<Session> findByClazzIdInAndDateBetweenOrderByDateAscStartTimeAsc(java.util.Collection<String> classIds,
                                                                       LocalDate from, LocalDate to);

    boolean existsByIdAndTeacherUserId(String id, String userId);

    boolean existsByIdAndClazzTeacherUserId(String id, String userId);

    /** GV-11: sessions a teacher actually taught (DONE) in [from, to]. */
    long countByTeacherIdAndStatusAndDateBetween(String teacherId, com.devteria.identity_service.enums.SessionStatus status,
                                                 LocalDate from, LocalDate to);
}
