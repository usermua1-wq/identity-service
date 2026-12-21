package com.devteria.identity_service.dto.response;

/** PH-08: where to transfer the fee, and what to write in the transfer. */
public record TransferInfoDTO(String bankName, String bankAccount, String bankHolder, String note) {
}
