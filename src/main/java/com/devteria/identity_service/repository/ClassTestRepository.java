package com.devteria.identity_service.repository;

import com.devteria.identity_service.entity.ClassTest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface ClassTestRepository extends JpaRepository<ClassTest, String> {
    @Query("select t from ClassTest t join fetch t.teacher te join fetch te.user where t.clazz.id = :classId order by t.date desc, t.createdAt desc")
    List<ClassTest> findByClass(String classId);
}
