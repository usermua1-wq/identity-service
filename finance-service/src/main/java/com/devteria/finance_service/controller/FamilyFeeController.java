package com.devteria.finance_service.controller;

import com.devteria.finance_service.dto.response.ApiResponse;
import com.devteria.finance_service.dto.response.InvoiceDTO;
import com.devteria.finance_service.dto.response.InvoiceDetailDTO;
import com.devteria.finance_service.dto.response.PaymentDTO;
import com.devteria.finance_service.service.FamilyFeeService;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** PH-08: invoices and payments of the family's children. */
@RestController
@RequestMapping("/family")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class FamilyFeeController {
    FamilyFeeService familyFeeService;

    @GetMapping("/students/{studentId}/invoices")
    ApiResponse<List<InvoiceDTO>> getInvoices(@PathVariable String studentId) {
        return ApiResponse.<List<InvoiceDTO>>builder().result(familyFeeService.getInvoices(studentId)).build();
    }

    @GetMapping("/students/{studentId}/payments")
    ApiResponse<List<PaymentDTO>> getPayments(@PathVariable String studentId) {
        return ApiResponse.<List<PaymentDTO>>builder().result(familyFeeService.getPayments(studentId)).build();
    }

    @GetMapping("/invoices/{invoiceId}")
    ApiResponse<InvoiceDetailDTO> getInvoice(@PathVariable String invoiceId) {
        return ApiResponse.<InvoiceDetailDTO>builder().result(familyFeeService.getInvoice(invoiceId)).build();
    }
}
