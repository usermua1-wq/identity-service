package com.devteria.log_service.repository;

import java.time.Instant;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.devteria.log_service.entity.QueryLog;

public interface QueryLogRepository extends JpaRepository<QueryLog, Long>, JpaSpecificationExecutor<QueryLog> {

    @Modifying
    @Query("delete from QueryLog q where q.occurredAt < :cutoff")
    int deleteOlderThan(@Param("cutoff") Instant cutoff);

    @Query("select distinct q.service from QueryLog q order by q.service")
    List<String> services();

    /** [service, apiName, httpMethod, pathPattern] of every API seen. */
    @Query("select distinct q.service, q.apiName, q.httpMethod, q.pathPattern from QueryLog q "
            + "where q.apiName is not null order by q.apiName")
    List<Object[]> apis();

    @Query("select distinct q.tables from QueryLog q where q.tables is not null")
    List<String> tableLists();
}
