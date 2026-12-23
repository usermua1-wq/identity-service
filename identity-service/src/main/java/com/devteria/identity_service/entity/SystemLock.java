package com.devteria.identity_service.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.FieldDefaults;

/**
 * A row that exists only to be locked, for work with no row of its own to lock (see {@link Name}). SystemLockRows
 * adds the rows at startup; RowLocks.system locks one until the transaction ends.
 */
@Entity
@Table(name = "system_locks")
@Getter
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class SystemLock {
    @Id
    @Column(length = 40)
    String name;

    public enum Name {
        /** Making the invoices of a month (also their codes PT…): two runs at once would bill students twice. */
        INVOICE_RUN,
        /** The next receipt code BL…. */
        RECEIPT_CODE,
        /** The next student code HS…. */
        STUDENT_CODE
    }
}
