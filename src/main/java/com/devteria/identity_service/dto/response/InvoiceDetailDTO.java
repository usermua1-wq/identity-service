package com.devteria.identity_service.dto.response;

import java.util.List;

/** An invoice with its lines and payments. transfer: shown while something is left to pay. */
public record InvoiceDetailDTO(InvoiceDTO invoice, List<InvoiceLineDTO> lines, List<PaymentDTO> payments,
                               TransferInfoDTO transfer) {
}
