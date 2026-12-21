package com.devteria.identity_service.enums;

/** DRAFT until the Admin issues it; then ISSUED, PARTIAL, PAID or OVERDUE by payments and the due date. VOID instead of deleting (BR-13). */
public enum InvoiceStatus {
    DRAFT, ISSUED, PARTIAL, PAID, OVERDUE, VOID
}
