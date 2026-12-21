package com.devteria.identity_service.controller;

import com.devteria.identity_service.dto.request.TeachingRegistrationRequest;
import com.devteria.identity_service.dto.response.ApiResponse;
import com.devteria.identity_service.dto.response.TeachingRegistrationDTO;
import com.devteria.identity_service.enums.RegistrationStatus;
import com.devteria.identity_service.service.TeachingRegistrationService;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Teaching registrations (beyond the spec). The same endpoints under /teacher (own registrations) and /admin (everyone's;
 * the Admin may register for a teacher). URL rules give each prefix its role.
 */
@RestController
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class TeachingRegistrationController {
    TeachingRegistrationService registrationService;

    @GetMapping({"/teacher/registrations", "/admin/registrations"})
    ApiResponse<List<TeachingRegistrationDTO>> list(@RequestParam(required = false) String teacherId,
                                                    @RequestParam(required = false) RegistrationStatus status) {
        return ApiResponse.<List<TeachingRegistrationDTO>>builder()
                .result(registrationService.list(teacherId, status))
                .build();
    }

    @PostMapping({"/teacher/registrations", "/admin/registrations"})
    ApiResponse<TeachingRegistrationDTO> create(@RequestBody @Valid TeachingRegistrationRequest request) {
        return ApiResponse.<TeachingRegistrationDTO>builder().result(registrationService.create(request)).build();
    }

    @PutMapping({"/teacher/registrations/{id}", "/admin/registrations/{id}"})
    ApiResponse<TeachingRegistrationDTO> update(@PathVariable String id,
                                                @RequestBody @Valid TeachingRegistrationRequest request) {
        return ApiResponse.<TeachingRegistrationDTO>builder().result(registrationService.update(id, request)).build();
    }

    @DeleteMapping({"/teacher/registrations/{id}", "/admin/registrations/{id}"})
    ApiResponse<Void> delete(@PathVariable String id) {
        registrationService.delete(id);
        return ApiResponse.<Void>builder().build();
    }
}
