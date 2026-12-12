package com.devteria.identity_service.enums;

/** CHARGE: the month's fee for one enrollment. ADJUSTMENT: the automatic settlement of the previous month (prepay). MANUAL: an Admin adjustment with a reason (BR-13). */
public enum InvoiceLineKind {
    CHARGE, ADJUSTMENT, MANUAL
}
