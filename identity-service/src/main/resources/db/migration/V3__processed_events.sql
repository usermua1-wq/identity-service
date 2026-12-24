-- Events from finance-service that were handled already (BillingEventService): each may be delivered more than once.
-- The fee tables (fee_plans, invoices, invoice_lines, payments) are no longer used here since finance-service has its
-- own database; it copies them on its first start (LegacyImport). They stay until a later migration removes them.
CREATE TABLE processed_events (
  id VARCHAR(40) NOT NULL,
  processed_at DATETIME(6) NOT NULL,
  PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
