package com.devteria.identity_service.controller;

import com.devteria.identity_service.dto.request.*;
import com.devteria.identity_service.dto.response.*;
import com.devteria.identity_service.enums.AbsenceStatus;
import com.devteria.identity_service.service.AbsenceService;
import com.devteria.identity_service.service.ReportService;
import com.devteria.identity_service.service.SessionService;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

/** Phase 3 for the Admin: sessions (AD-06), absences and makeups (AD-09), reports (AD-12). */
@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AdminSessionController {
    SessionService sessionService;
    AbsenceService absenceService;
    ReportService reportService;

    @GetMapping("/sessions")
    ApiResponse<List<SessionDTO>> getSessions(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String classId,
            @RequestParam(required = false) String teacherId,
            @RequestParam(required = false) String roomId) {
        return ok(sessionService.getSessions(from, to, classId, teacherId, roomId));
    }

    @GetMapping("/sessions/{id}")
    ApiResponse<SessionDetailDTO> getSession(@PathVariable String id) {
        return ok(sessionService.getSessionForAdmin(id));
    }

    @PostMapping("/sessions/generate")
    ApiResponse<Map<String, Integer>> generate(@RequestBody @Valid GenerateSessionsRequest request) {
        return ok(Map.of("created", sessionService.generate(request)));
    }

    @PostMapping("/sessions/{id}/cancel")
    ApiResponse<SessionDTO> cancel(@PathVariable String id, @RequestBody(required = false) @Valid CancelSessionRequest request) {
        return ok(sessionService.cancel(id, request == null ? null : request.reason()));
    }

    @PostMapping("/sessions/{id}/reschedule")
    ApiResponse<SessionDTO> reschedule(@PathVariable String id, @RequestBody @Valid RescheduleRequest request) {
        return ok(sessionService.reschedule(id, request));
    }

    @PostMapping("/sessions/{id}/substitute")
    ApiResponse<SessionDTO> substitute(@PathVariable String id, @RequestBody @Valid SubstituteRequest request) {
        return ok(sessionService.substitute(id, request.teacherId()));
    }

    @PutMapping("/sessions/{id}/attendance")
    ApiResponse<SessionDetailDTO> mark(@PathVariable String id, @RequestBody @Valid AttendanceRequest request) {
        return ok(sessionService.markAsAdmin(id, request));
    }

    @PostMapping("/sessions/{id}/close")
    ApiResponse<SessionDTO> close(@PathVariable String id, @RequestBody @Valid CloseSessionRequest request) {
        return ok(sessionService.closeAsAdmin(id, request));
    }

    @PostMapping("/classes/{classId}/sessions")
    ApiResponse<SessionDTO> createMakeupSession(@PathVariable String classId,
                                                @RequestBody @Valid MakeupSessionRequest request) {
        return ok(sessionService.createMakeupSession(classId, request));
    }

    @GetMapping("/absence-notices")
    ApiResponse<PageDTO<AbsenceDTO>> getAbsences(
            @RequestParam(required = false) AbsenceStatus status,
            @RequestParam(required = false) Boolean hasMakeup,
            @RequestParam(required = false) String classId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ok(absenceService.search(status, hasMakeup, classId, from, to,
                Pages.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"))));
    }

    @GetMapping("/absence-notices/{id}/makeup-options")
    ApiResponse<List<SessionDTO>> makeupOptions(@PathVariable String id) {
        return ok(absenceService.makeupOptions(id));
    }

    @PutMapping("/absence-notices/{id}/makeup")
    ApiResponse<AbsenceDTO> assignMakeup(@PathVariable String id, @RequestBody @Valid MakeupRequest request) {
        return ok(absenceService.assignMakeup(id, request.sessionId()));
    }

    @DeleteMapping("/absence-notices/{id}/makeup")
    ApiResponse<AbsenceDTO> removeMakeup(@PathVariable String id) {
        return ok(absenceService.removeMakeup(id));
    }

    @GetMapping("/reports/attendance")
    ApiResponse<AttendanceReportDTO> attendanceReport(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String classId) {
        return ok(reportService.attendance(from, to, classId));
    }

    /** month: "yyyy-MM". */
    @GetMapping("/reports/teaching")
    ApiResponse<TeachingReportDTO> teachingReport(@RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return ok(reportService.teaching(month));
    }

    private static <T> ApiResponse<T> ok(T result) {
        return ApiResponse.<T>builder().result(result).build();
    }
}
