package com.devteria.identity_service.controller;

import com.devteria.identity_service.dto.request.DateRequest;
import com.devteria.identity_service.dto.request.DiscountRequest;
import com.devteria.identity_service.dto.request.EnrollmentRequest;
import com.devteria.identity_service.dto.request.TransferRequest;
import com.devteria.identity_service.dto.response.ApiResponse;
import com.devteria.identity_service.dto.response.EnrollmentDTO;
import com.devteria.identity_service.service.EnrollmentService;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.web.bind.annotation.*;

/** AD-08: enrollments. */
@RestController
@RequestMapping("/admin/enrollments")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AdminEnrollmentController {
    EnrollmentService enrollmentService;

    @PostMapping
    ApiResponse<EnrollmentDTO> enroll(@RequestBody @Valid EnrollmentRequest request) {
        return ok(enrollmentService.enroll(request));
    }

    @PostMapping("/{id}/activate")
    ApiResponse<EnrollmentDTO> activate(@PathVariable String id) {
        return ok(enrollmentService.activate(id));
    }

    @PostMapping("/{id}/hold")
    ApiResponse<EnrollmentDTO> hold(@PathVariable String id) {
        return ok(enrollmentService.hold(id));
    }

    @PostMapping("/{id}/resume")
    ApiResponse<EnrollmentDTO> resume(@PathVariable String id) {
        return ok(enrollmentService.resume(id));
    }

    @PostMapping("/{id}/leave")
    ApiResponse<EnrollmentDTO> leave(@PathVariable String id, @RequestBody(required = false) DateRequest request) {
        return ok(enrollmentService.leave(id, request == null ? null : request.date()));
    }

    @PostMapping("/{id}/transfer")
    ApiResponse<EnrollmentDTO> transfer(@PathVariable String id, @RequestBody @Valid TransferRequest request) {
        return ok(enrollmentService.transfer(id, request));
    }

    @PutMapping("/{id}/discount")
    ApiResponse<EnrollmentDTO> updateDiscount(@PathVariable String id, @RequestBody @Valid DiscountRequest request) {
        return ok(enrollmentService.updateDiscount(id, request.discountPercent(), request.reason()));
    }

    private static ApiResponse<EnrollmentDTO> ok(EnrollmentDTO enrollment) {
        return ApiResponse.<EnrollmentDTO>builder().result(enrollment).build();
    }
}
