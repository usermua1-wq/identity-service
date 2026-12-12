package com.devteria.identity_service.controller;

import com.devteria.identity_service.dto.response.*;
import com.devteria.identity_service.enums.ClassStatus;
import com.devteria.identity_service.service.CatalogService;
import com.devteria.identity_service.service.TeacherPortalService;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** GV-02/03. URL rule /teacher/** and @PreAuthorize on the services both require TEACHER. */
@RestController
@RequestMapping("/teacher")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class TeacherPortalController {
    TeacherPortalService teacherPortalService;
    CatalogService catalogService;

    @GetMapping("/profile")
    ApiResponse<TeacherDTO> getMyProfile() {
        return ApiResponse.<TeacherDTO>builder().result(teacherPortalService.getMyProfile()).build();
    }

    @GetMapping("/classes")
    ApiResponse<List<ClassDTO>> getMyClasses(@RequestParam(required = false) ClassStatus status) {
        return ApiResponse.<List<ClassDTO>>builder().result(teacherPortalService.getMyClasses(status)).build();
    }

    @GetMapping("/classes/{classId}")
    ApiResponse<ClassDTO> getMyClass(@PathVariable String classId) {
        return ApiResponse.<ClassDTO>builder().result(teacherPortalService.getMyClass(classId)).build();
    }

    @GetMapping("/classes/{classId}/students")
    ApiResponse<List<ClassStudentDTO>> getClassStudents(@PathVariable String classId) {
        return ApiResponse.<List<ClassStudentDTO>>builder()
                .result(teacherPortalService.getClassStudents(classId))
                .build();
    }

    @GetMapping("/subjects")
    ApiResponse<List<SubjectDTO>> getSubjects() {
        return ApiResponse.<List<SubjectDTO>>builder().result(catalogService.getSubjects()).build();
    }

    @GetMapping("/rooms")
    ApiResponse<List<RoomDTO>> getRooms() {
        return ApiResponse.<List<RoomDTO>>builder().result(catalogService.getRooms()).build();
    }
}
