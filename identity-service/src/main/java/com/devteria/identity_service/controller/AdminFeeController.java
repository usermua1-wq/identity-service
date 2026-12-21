package com.devteria.identity_service.controller;

import com.devteria.identity_service.dto.request.*;
import com.devteria.identity_service.dto.response.*;
import com.devteria.identity_service.enums.InvoiceStatus;
import com.devteria.identity_service.service.FeePlanService;
import com.devteria.identity_service.service.InvoiceService;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.YearMonth;
import java.util.List;
import java.util.Map;

/** Phase 4 for the Admin (AD-10, AD-12): fee plans, invoices, payments, debts, revenue. */
@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AdminFeeController {
    FeePlanService feePlanService;
    InvoiceService invoiceService;

    @GetMapping("/classes/{classId}/fee-plans")
    ApiResponse<List<FeePlanDTO>> getPlans(@PathVariable String classId) {
        return ok(feePlanService.getPlans(classId));
    }

    @PostMapping("/classes/{classId}/fee-plans")
    ApiResponse<FeePlanDTO> createPlan(@PathVariable String classId, @RequestBody @Valid FeePlanRequest request) {
        return ok(feePlanService.create(classId, request));
    }

    @DeleteMapping("/classes/{classId}/fee-plans/{planId}")
    ApiResponse<Void> deletePlan(@PathVariable String classId, @PathVariable String planId) {
        feePlanService.delete(classId, planId);
        return ok(null);
    }

    @GetMapping("/invoices")
    ApiResponse<PageDTO<InvoiceDTO>> getInvoices(
            @RequestParam(required = false) String period,
            @RequestParam(required = false) InvoiceStatus status,
            @RequestParam(required = false) String classId,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ok(invoiceService.search(period, status, classId, q,
                Pages.of(page, size, Sort.by(Sort.Direction.DESC, "period").and(Sort.by("code")))));
    }

    @GetMapping("/invoices/{id}")
    ApiResponse<InvoiceDetailDTO> getInvoice(@PathVariable String id) {
        return ok(invoiceService.get(id));
    }

    @PostMapping("/invoices/generate")
    ApiResponse<InvoiceGenerationDTO> generate(@RequestBody @Valid PeriodRequest request) {
        return ok(invoiceService.generate(request.period()));
    }

    @PostMapping("/invoices/{id}/issue")
    ApiResponse<InvoiceDTO> issue(@PathVariable String id) {
        return ok(invoiceService.issue(id));
    }

    @PostMapping("/invoices/issue-all")
    ApiResponse<Map<String, Integer>> issueAll(@RequestBody @Valid PeriodRequest request) {
        return ok(Map.of("issued", invoiceService.issueAll(request.period())));
    }

    @PostMapping("/invoices/{id}/void")
    ApiResponse<InvoiceDTO> voidInvoice(@PathVariable String id, @RequestBody @Valid VoidInvoiceRequest request) {
        return ok(invoiceService.voidInvoice(id, request.reason()));
    }

    @PostMapping("/invoices/{id}/lines")
    ApiResponse<InvoiceDetailDTO> addLine(@PathVariable String id, @RequestBody @Valid ManualLineRequest request) {
        return ok(invoiceService.addManualLine(id, request));
    }

    @DeleteMapping("/invoices/{id}/lines/{lineId}")
    ApiResponse<InvoiceDetailDTO> removeLine(@PathVariable String id, @PathVariable String lineId) {
        return ok(invoiceService.removeManualLine(id, lineId));
    }

    @PostMapping("/invoices/{id}/payments")
    ApiResponse<PaymentDTO> pay(@PathVariable String id, @RequestBody @Valid PaymentRequest request) {
        return ok(invoiceService.pay(id, request));
    }

    /** The printable receipt (biên lai). */
    @GetMapping("/payments/{paymentId}")
    ApiResponse<PaymentDTO> receipt(@PathVariable String paymentId) {
        return ok(invoiceService.receipt(paymentId));
    }

    @GetMapping("/debts")
    ApiResponse<DebtReportDTO> debts(@RequestParam(required = false) String period,
                                     @RequestParam(required = false) String classId) {
        return ok(invoiceService.debts(period, classId));
    }

    @PostMapping("/debts/remind")
    ApiResponse<Map<String, Integer>> remind(@RequestBody(required = false) RemindRequest request) {
        return ok(Map.of("reminded", invoiceService.remind(request == null ? null : request.invoiceIds())));
    }

    /** month: "yyyy-MM". */
    @GetMapping("/reports/revenue")
    ApiResponse<RevenueReportDTO> revenue(@RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return ok(invoiceService.revenue(month));
    }

    private static <T> ApiResponse<T> ok(T result) {
        return ApiResponse.<T>builder().result(result).build();
    }
}
