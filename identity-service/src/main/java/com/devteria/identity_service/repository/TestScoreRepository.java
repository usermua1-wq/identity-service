package com.devteria.identity_service.repository;

import com.devteria.identity_service.entity.TestScore;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;

public interface TestScoreRepository extends JpaRepository<TestScore, String> {
    @Query("select s from TestScore s join fetch s.student where s.test.id = :testId")
    List<TestScore> findByTestId(String testId);

    @Query("select s from TestScore s join fetch s.test t join fetch t.clazz where t.id in :testIds")
    List<TestScore> findByTestIds(Collection<String> testIds);

    /** BR-09: a student's published scores only, oldest test first (the progress chart's order). */
    @Query("""
            select s from TestScore s join fetch s.test t join fetch t.clazz
            where s.student.id = :studentId and t.published = true
            order by t.date asc, t.createdAt asc
            """)
    List<TestScore> findPublishedForStudent(String studentId);

    /** test id → how many scores, for the list. */
    @Query("select s.test.id, count(s) from TestScore s where s.test.id in :testIds group by s.test.id")
    List<Object[]> countByTest(Collection<String> testIds);

    /** Admin (read only): every score of a student, drafts included, oldest test first. */
    @Query("""
            select s from TestScore s join fetch s.test t join fetch t.clazz
            where s.student.id = :studentId
            order by t.date asc, t.createdAt asc
            """)
    List<TestScore> findAllForStudent(String studentId);
}
