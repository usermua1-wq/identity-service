package com.devteria.identity_service.controller;

import com.devteria.identity_service.dto.response.ApiResponse;
import com.devteria.identity_service.dto.response.StudentClassDTO;
import com.devteria.identity_service.dto.response.StudentProfileDTO;
import com.devteria.identity_service.service.FamilyPortalService;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** PH-01/03. URL rule /family/** and @PreAuthorize on the service both require FAMILY. */
@RestController
@RequestMapping("/family")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class FamilyPortalController {
    FamilyPortalService familyPortalService;

    @GetMapping("/students")
    ApiResponse<List<StudentProfileDTO>> getMyStudents() {
        return ApiResponse.<List<StudentProfileDTO>>builder().result(familyPortalService.getMyStudents()).build();
    }

    @GetMapping("/students/{studentId}")
    ApiResponse<StudentProfileDTO> getStudent(@PathVariable String studentId) {
        return ApiResponse.<StudentProfileDTO>builder().result(familyPortalService.getStudent(studentId)).build();
    }

    @GetMapping("/students/{studentId}/classes")
    ApiResponse<List<StudentClassDTO>> getStudentClasses(@PathVariable String studentId) {
        return ApiResponse.<List<StudentClassDTO>>builder()
                .result(familyPortalService.getStudentClasses(studentId))
                .build();
    }
}
