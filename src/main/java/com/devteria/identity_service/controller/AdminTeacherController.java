package com.devteria.identity_service.controller;

import com.devteria.identity_service.dto.request.TeacherDeactivationRequest;
import com.devteria.identity_service.dto.request.TeacherRequest;
import com.devteria.identity_service.dto.response.ApiResponse;
import com.devteria.identity_service.dto.response.PageDTO;
import com.devteria.identity_service.dto.response.TeacherCredentialDTO;
import com.devteria.identity_service.dto.response.TeacherDTO;
import com.devteria.identity_service.enums.TeacherStatus;
import com.devteria.identity_service.service.TeacherService;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.*;

/** AD-04: teachers. */
@RestController
@RequestMapping("/admin/teachers")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AdminTeacherController {
    TeacherService teacherService;

    @PostMapping
    ApiResponse<TeacherCredentialDTO> createTeacher(@RequestBody @Valid TeacherRequest request) {
        return ApiResponse.<TeacherCredentialDTO>builder().result(teacherService.createTeacher(request)).build();
    }

    @GetMapping
    ApiResponse<PageDTO<TeacherDTO>> getTeachers(@RequestParam(required = false) String q,
                                                 @RequestParam(required = false) TeacherStatus status,
                                                 @RequestParam(required = false) String subjectId,
                                                 @RequestParam(defaultValue = "0") int page,
                                                 @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.<PageDTO<TeacherDTO>>builder()
                .result(teacherService.getTeachers(q, status, subjectId,
                        Pages.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"))))
                .build();
    }

    @GetMapping("/{teacherId}")
    ApiResponse<TeacherDTO> getTeacher(@PathVariable String teacherId) {
        return ApiResponse.<TeacherDTO>builder().result(teacherService.getTeacher(teacherId)).build();
    }

    @PutMapping("/{teacherId}")
    ApiResponse<TeacherDTO> updateTeacher(@PathVariable String teacherId, @RequestBody @Valid TeacherRequest request) {
        return ApiResponse.<TeacherDTO>builder().result(teacherService.updateTeacher(teacherId, request)).build();
    }

    @PostMapping("/{teacherId}/deactivate")
    ApiResponse<TeacherDTO> deactivateTeacher(@PathVariable String teacherId,
                                              @RequestBody(required = false) TeacherDeactivationRequest request) {
        return ApiResponse.<TeacherDTO>builder()
                .result(teacherService.deactivateTeacher(teacherId, request))
                .build();
    }

    @PostMapping("/{teacherId}/activate")
    ApiResponse<TeacherDTO> activateTeacher(@PathVariable String teacherId) {
        return ApiResponse.<TeacherDTO>builder().result(teacherService.activateTeacher(teacherId)).build();
    }
}
