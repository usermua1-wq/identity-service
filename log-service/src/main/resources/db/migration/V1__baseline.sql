-- Schema as of 2026-12-23, when Flyway took over from Hibernate's ddl-auto.
-- A database that already has tables is marked as version 1 and does not run this file; an empty one does.
SET FOREIGN_KEY_CHECKS = 0;

CREATE TABLE `request_logs` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `api_name` varchar(200) DEFAULT NULL,
  `duration_ms` bigint NOT NULL,
  `error` varchar(1000) DEFAULT NULL,
  `http_method` varchar(10) DEFAULT NULL,
  `http_status` int DEFAULT NULL,
  `occurred_at` datetime(6) NOT NULL,
  `path` varchar(500) DEFAULT NULL,
  `path_pattern` varchar(300) DEFAULT NULL,
  `queries_json` mediumtext NOT NULL,
  `query_count` int NOT NULL,
  `request_id` varchar(64) DEFAULT NULL,
  `service` varchar(64) NOT NULL,
  `sql_text` mediumtext NOT NULL,
  `statement_types` varchar(100) DEFAULT NULL,
  `success` bit(1) NOT NULL,
  `tables` varchar(2000) DEFAULT NULL,
  `username` varchar(100) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `ix_request_logs_occurred_at` (`occurred_at`),
  KEY `ix_request_logs_service_api` (`service`,`api_name`),
  KEY `ix_request_logs_request_id` (`request_id`),
  KEY `ix_request_logs_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

SET FOREIGN_KEY_CHECKS = 1;
