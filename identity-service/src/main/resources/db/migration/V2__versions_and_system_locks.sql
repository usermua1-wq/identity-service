-- Optimistic locking (@Version): a write based on an outdated copy of the row is refused instead of overwriting it.
ALTER TABLE enrollments ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE invoices ADD COLUMN version BIGINT NOT NULL DEFAULT 0;

-- One row per kind of work that must run one at a time (see SystemLock); SystemLockRows adds the rows at startup.
CREATE TABLE system_locks (
  name VARCHAR(40) NOT NULL,
  PRIMARY KEY (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
