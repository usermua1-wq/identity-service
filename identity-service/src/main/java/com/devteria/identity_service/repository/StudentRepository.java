package com.devteria.identity_service.repository;

import com.devteria.identity_service.entity.Student;
import com.devteria.identity_service.enums.StudentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface StudentRepository extends JpaRepository<Student, String>, JpaSpecificationExecutor<Student> {
    /** The highest code, e.g. HS00042, or null when there is no student yet. */
    @Query("select max(s.code) from Student s")
    String findMaxCode();

    /** For finance-service (BillingDataService). */
    @Query("select new com.devteria.identity_service.dto.internal.BillingData$Student(s.id, s.code, s.fullName) from Student s")
    List<com.devteria.identity_service.dto.internal.BillingData.Student> findForBilling();

    boolean existsByLevelId(String levelId);

    boolean existsBySchoolId(String schoolId);

    /** Student counts per free-text school grade ("9", "Lớp 9", "10A1"...), for the dashboard. */
    @Query("select s.schoolGrade, count(s) from Student s where s.status = :status group by s.schoolGrade")
    List<Object[]> countBySchoolGrade(StudentStatus status);
}
