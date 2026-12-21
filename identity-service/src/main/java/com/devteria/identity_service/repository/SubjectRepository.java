package com.devteria.identity_service.repository;

import com.devteria.identity_service.entity.Subject;
import com.devteria.identity_service.enums.SubjectGrade;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SubjectRepository extends JpaRepository<Subject, String> {
    /** A null grade matches subjects without a grade. */
    boolean existsByNameIgnoreCaseAndGrade(String name, SubjectGrade grade);

    boolean existsByNameIgnoreCaseAndGradeAndIdNot(String name, SubjectGrade grade, String id);
}
