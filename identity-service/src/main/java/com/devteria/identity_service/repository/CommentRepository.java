package com.devteria.identity_service.repository;

import com.devteria.identity_service.entity.Comment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface CommentRepository extends JpaRepository<Comment, String> {
    @Query("select c from Comment c join fetch c.student join fetch c.teacher t join fetch t.user where c.session.id = :sessionId")
    List<Comment> findBySessionId(String sessionId);

    Optional<Comment> findBySessionIdAndStudentId(String sessionId, String studentId);

    @Query("""
            select c from Comment c join fetch c.student join fetch c.teacher t join fetch t.user
            where c.clazz.id = :classId and c.type = com.devteria.identity_service.enums.CommentType.MONTHLY
              and c.period = :period
            """)
    List<Comment> findMonthly(String classId, String period);

    Optional<Comment> findByClazzIdAndStudentIdAndPeriod(String classId, String studentId, String period);

    /** Everything written about a student, newest first (sessions by their date, monthly ones by month). */
    @Query("""
            select c from Comment c join fetch c.clazz left join fetch c.session join fetch c.teacher t join fetch t.user
            where c.student.id = :studentId
            order by c.createdAt desc
            """)
    List<Comment> findByStudent(String studentId);
}
