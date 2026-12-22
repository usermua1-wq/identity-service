package com.devteria.log_service.repository;

import java.time.Instant;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.devteria.log_service.entity.RequestLog;

public interface RequestLogRepository extends JpaRepository<RequestLog, Long>, JpaSpecificationExecutor<RequestLog> {

    @Modifying
    @Query("delete from RequestLog r where r.occurredAt < :cutoff")
    int deleteOlderThan(@Param("cutoff") Instant cutoff);

    @Query("select distinct r.service from RequestLog r order by r.service")
    List<String> services();

    /** [service, apiName, httpMethod, pathPattern] of every API seen. */
    @Query("select distinct r.service, r.apiName, r.httpMethod, r.pathPattern from RequestLog r "
            + "where r.apiName is not null order by r.apiName")
    List<Object[]> apis();

    @Query("select distinct r.tables from RequestLog r where r.tables is not null")
    List<String> tableLists();
}
