-- The tables as they were in identity_service, without foreign keys into it (students, classes and enrollments are
-- known here only by id), plus: invoice_lines.class_id, outbox, legacy_import.
CREATE TABLE fee_plans (
  id varchar(255) NOT NULL,
  class_id varchar(255) NOT NULL,
  type enum('MONTHLY','PER_SESSION') NOT NULL,
  unit_price bigint NOT NULL,
  effective_from date NOT NULL,
  created_at datetime(6) DEFAULT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_fee_plans_class_from (class_id, effective_from)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE invoices (
  id varchar(255) NOT NULL,
  code varchar(20) NOT NULL,
  student_id varchar(255) NOT NULL,
  period varchar(7) NOT NULL,
  total bigint NOT NULL,
  discount bigint NOT NULL,
  previous_debt bigint NOT NULL,
  amount_due bigint NOT NULL,
  paid_amount bigint NOT NULL,
  due_date date DEFAULT NULL,
  status enum('DRAFT','ISSUED','OVERDUE','PAID','PARTIAL','VOID') NOT NULL,
  issued_at datetime(6) DEFAULT NULL,
  carried_to_id varchar(255) DEFAULT NULL,
  reminded_at datetime(6) DEFAULT NULL,
  due_soon_at datetime(6) DEFAULT NULL,
  void_reason varchar(500) DEFAULT NULL,
  version bigint NOT NULL DEFAULT 0,
  created_at datetime(6) DEFAULT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_invoices_code (code),
  KEY idx_invoices_period (period),
  KEY idx_invoices_student (student_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE invoice_lines (
  id varchar(255) NOT NULL,
  invoice_id varchar(255) NOT NULL,
  enrollment_id varchar(255) DEFAULT NULL,
  class_id varchar(255) DEFAULT NULL,
  kind enum('ADJUSTMENT','CHARGE','MANUAL') NOT NULL,
  period varchar(7) NOT NULL,
  description varchar(300) NOT NULL,
  fee_type enum('MONTHLY','PER_SESSION') DEFAULT NULL,
  billable_sessions int NOT NULL,
  planned_sessions int NOT NULL,
  unit_price bigint NOT NULL,
  discount_percent int NOT NULL,
  amount bigint NOT NULL,
  discount bigint NOT NULL,
  reason varchar(500) DEFAULT NULL,
  created_by varchar(255) DEFAULT NULL,
  sort_order int NOT NULL,
  PRIMARY KEY (id),
  KEY idx_invoice_lines_enrollment (enrollment_id),
  KEY idx_invoice_lines_class (class_id),
  CONSTRAINT fk_invoice_lines_invoice FOREIGN KEY (invoice_id) REFERENCES invoices (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE payments (
  id varchar(255) NOT NULL,
  code varchar(20) NOT NULL,
  invoice_id varchar(255) NOT NULL,
  amount bigint NOT NULL,
  method enum('CASH','TRANSFER') NOT NULL,
  paid_at datetime(6) NOT NULL,
  received_by varchar(255) NOT NULL,
  note varchar(500) DEFAULT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_payments_code (code),
  KEY idx_payments_invoice (invoice_id),
  KEY idx_payments_paid_at (paid_at),
  CONSTRAINT fk_payments_invoice FOREIGN KEY (invoice_id) REFERENCES invoices (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- One row per kind of work that must run one at a time (see SystemLock); SystemLockRows adds the rows at startup.
CREATE TABLE system_locks (
  name varchar(40) NOT NULL,
  PRIMARY KEY (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Audit rows and alerts waiting to be delivered to the identity service (Outbox, OutboxSender).
CREATE TABLE outbox (
  id bigint NOT NULL AUTO_INCREMENT,
  payload longtext NOT NULL,
  created_at datetime(6) NOT NULL,
  attempts int NOT NULL DEFAULT 0,
  last_error varchar(500) DEFAULT NULL,
  PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- One row once the fee data from before the split was copied (LegacyImport), with what was copied.
CREATE TABLE legacy_import (
  id int NOT NULL,
  source varchar(64) NOT NULL,
  imported_at datetime(6) NOT NULL,
  fee_plans bigint DEFAULT NULL,
  invoices bigint DEFAULT NULL,
  invoice_lines bigint DEFAULT NULL,
  payments bigint DEFAULT NULL,
  amount_due bigint DEFAULT NULL,
  amount_paid bigint DEFAULT NULL,
  PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
