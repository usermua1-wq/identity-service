package com.devteria.identity_service.dto.request;

import java.util.List;

/** AD-10: invoices to remind families about; empty or left out = everyone who still owes. */
public record RemindRequest(List<String> invoiceIds) {
}
