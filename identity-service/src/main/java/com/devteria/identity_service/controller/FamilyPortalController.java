package com.devteria.identity_service.controller;

import com.devteria.identity_service.dto.request.AbsenceRequest;
import com.devteria.identity_service.dto.response.*;
import com.devteria.identity_service.service.AbsenceService;
import com.devteria.identity_service.service.FamilyPortalService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDate;
import java.time.YearMonth;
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
    AbsenceService absenceService;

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

    /** PH-04: the student's sessions in [from, to] (at most about two months). */
    @GetMapping("/students/{studentId}/sessions")
    ApiResponse<List<StudentSessionDTO>> getStudentSessions(
            @PathVariable String studentId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ApiResponse.<List<StudentSessionDTO>>builder()
                .result(familyPortalService.getStudentSessions(studentId, from, to))
                .build();
    }

    /** PH-05: month as "yyyy-MM". */
    @GetMapping("/students/{studentId}/attendance")
    ApiResponse<StudentAttendanceDTO> getStudentAttendance(
            @PathVariable String studentId,
            @RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return ApiResponse.<StudentAttendanceDTO>builder()
                .result(familyPortalService.getStudentAttendance(studentId, month))
                .build();
    }

    @GetMapping("/students/{studentId}/absences")
    ApiResponse<List<AbsenceDTO>> getAbsences(@PathVariable String studentId) {
        return ApiResponse.<List<AbsenceDTO>>builder().result(absenceService.getForStudent(studentId)).build();
    }

    /** PH-06: report one or more upcoming sessions. */
    @PostMapping("/students/{studentId}/absences")
    ApiResponse<List<AbsenceDTO>> reportAbsence(@PathVariable String studentId,
                                                @RequestBody @Valid AbsenceRequest request) {
        return ApiResponse.<List<AbsenceDTO>>builder().result(absenceService.report(studentId, request)).build();
    }

    @PostMapping("/absences/{absenceId}/cancel")
    ApiResponse<AbsenceDTO> cancelAbsence(@PathVariable String absenceId) {
        return ApiResponse.<AbsenceDTO>builder().result(absenceService.cancel(absenceId)).build();
    }
}
