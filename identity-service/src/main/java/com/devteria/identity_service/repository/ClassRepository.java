package com.devteria.identity_service.repository;

import com.devteria.identity_service.entity.Clazz;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;

public interface ClassRepository extends JpaRepository<Clazz, String>, JpaSpecificationExecutor<Clazz> {
    /**
     * BR-04 candidates: open classes, other than excludeId, whose dates overlap [start, end]
     * and that share the teacher or the room.
     */
    @Query("""
            select c from Clazz c
            where c.closed = false and c.id <> :excludeId
              and c.startDate <= :end and c.endDate >= :start
              and (c.teacher.id = :teacherId or c.room.id = :roomId)
            """)
    List<Clazz> findOpenOverlapping(String excludeId, LocalDate start, LocalDate end, String teacherId, String roomId);

    @Query("select c from Clazz c where c.closed = false and c.teacher.id = :teacherId order by c.startDate")
    List<Clazz> findOpenByTeacherId(String teacherId);

    @Query("select c from Clazz c where c.closed = false order by c.startDate")
    List<Clazz> findAllOpen();

    @Query("select c from Clazz c where c.closed = false and c.subject.id = :subjectId")
    List<Clazz> findOpenBySubjectId(String subjectId);

    /** For finance-service (BillingDataService). */
    @Query("select new com.devteria.identity_service.dto.internal.BillingData$Named(c.id, c.name) from Clazz c")
    List<com.devteria.identity_service.dto.internal.BillingData.Named> findNames();

    boolean existsByIdAndTeacherUserId(String id, String userId);

    boolean existsBySubjectId(String subjectId);

    boolean existsByLevelId(String levelId);

    boolean existsByRoomId(String roomId);

    @Query("select coalesce(max(c.maxStudents), 0) from Clazz c where c.room.id = :roomId and c.closed = false")
    int findLargestOpenClassSize(String roomId);
}
