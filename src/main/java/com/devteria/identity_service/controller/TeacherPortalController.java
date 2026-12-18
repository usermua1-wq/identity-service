package com.devteria.identity_service.controller;

import com.devteria.identity_service.dto.response.*;
import com.devteria.identity_service.enums.ClassStatus;
import com.devteria.identity_service.dto.request.AttendanceRequest;
import com.devteria.identity_service.dto.request.CloseSessionRequest;
import com.devteria.identity_service.service.CatalogService;
import com.devteria.identity_service.service.SessionService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDate;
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
    SessionService sessionService;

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

    /** For registering teaching time (beyond the spec). */
    @GetMapping("/levels")
    ApiResponse<List<LevelDTO>> getLevels() {
        return ApiResponse.<List<LevelDTO>>builder().result(catalogService.getLevels()).build();
    }

    @GetMapping("/rooms")
    ApiResponse<List<RoomDTO>> getRooms() {
        return ApiResponse.<List<RoomDTO>>builder().result(catalogService.getRooms()).build();
    }

    /** GV-01/02: sessions in [from, to] the teacher teaches or that belong to their classes. */
    @GetMapping("/sessions")
    ApiResponse<List<SessionDTO>> getMySessions(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ApiResponse.<List<SessionDTO>>builder().result(sessionService.getMySessions(from, to)).build();
    }

    @GetMapping("/sessions/{sessionId}")
    ApiResponse<SessionDetailDTO> getSession(@PathVariable String sessionId) {
        return ApiResponse.<SessionDetailDTO>builder().result(sessionService.getSessionForTeacher(sessionId)).build();
    }

    /** GV-04: save attendance for some or all students. */
    @PutMapping("/sessions/{sessionId}/attendance")
    ApiResponse<SessionDetailDTO> markAttendance(@PathVariable String sessionId,
                                                 @RequestBody @Valid AttendanceRequest request) {
        return ApiResponse.<SessionDetailDTO>builder()
                .result(sessionService.markAsTeacher(sessionId, request))
                .build();
    }

    /** GV-05: what was taught; the session becomes DONE. */
    @PostMapping("/sessions/{sessionId}/close")
    ApiResponse<SessionDTO> closeSession(@PathVariable String sessionId,
                                         @RequestBody @Valid CloseSessionRequest request) {
        return ApiResponse.<SessionDTO>builder().result(sessionService.closeAsTeacher(sessionId, request)).build();
    }
}
