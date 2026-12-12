package com.devteria.identity_service.repository;

import com.devteria.identity_service.entity.HomeworkResult;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;

public interface HomeworkResultRepository extends JpaRepository<HomeworkResult, String> {
    @Query("select r from HomeworkResult r join fetch r.student where r.homework.id = :homeworkId")
    List<HomeworkResult> findByHomeworkId(String homeworkId);

    boolean existsByHomeworkId(String homeworkId);

    @Query("select r from HomeworkResult r where r.student.id = :studentId and r.homework.id in :homeworkIds")
    List<HomeworkResult> findForStudent(String studentId, Collection<String> homeworkIds);

    /** homework id → how many students are marked, for the list. */
    @Query("select r.homework.id, count(r) from HomeworkResult r where r.homework.id in :homeworkIds group by r.homework.id")
    List<Object[]> countByHomework(Collection<String> homeworkIds);
}
