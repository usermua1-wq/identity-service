package com.devteria.identity_service.repository;

import com.devteria.identity_service.entity.Student;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface StudentRepository extends JpaRepository<Student, String>, JpaSpecificationExecutor<Student> {
    /** The highest code, e.g. HS00042, or null when there is no student yet. */
    @Query("select max(s.code) from Student s")
    String findMaxCode();
}
