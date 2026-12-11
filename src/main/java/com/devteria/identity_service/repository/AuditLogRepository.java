package com.devteria.identity_service.repository;

import com.devteria.identity_service.entity.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long>, JpaSpecificationExecutor<AuditLog> {
    @Query("select distinct a.tableName from AuditLog a order by a.tableName")
    List<String> findDistinctTableNames();
}
