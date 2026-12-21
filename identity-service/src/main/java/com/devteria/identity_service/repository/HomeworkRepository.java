package com.devteria.identity_service.repository;

import com.devteria.identity_service.entity.Homework;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;

public interface HomeworkRepository extends JpaRepository<Homework, String> {
    @Query("select h from Homework h join fetch h.teacher t join fetch t.user where h.clazz.id = :classId order by h.dueDate desc, h.createdAt desc")
    List<Homework> findByClass(String classId);

    @Query("select h from Homework h join fetch h.clazz where h.clazz.id in :classIds order by h.dueDate desc, h.createdAt desc")
    List<Homework> findByClasses(Collection<String> classIds);
}
