package com.devteria.identity_service.controller;

import com.devteria.identity_service.dto.request.ClassRequest;
import com.devteria.identity_service.dto.request.ClassUpdateRequest;
import com.devteria.identity_service.dto.response.*;
import com.devteria.identity_service.enums.ClassStatus;
import com.devteria.identity_service.service.ClassService;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** AD-05: classes and the timetable. */
@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AdminClassController {
    ClassService classService;

    @PostMapping("/classes")
    ApiResponse<ClassDTO> createClass(@RequestBody @Valid ClassRequest request) {
        return ApiResponse.<ClassDTO>builder().result(classService.createClass(request)).build();
    }

    @GetMapping("/classes")
    ApiResponse<PageDTO<ClassDTO>> getClasses(@RequestParam(required = false) String q,
                                              @RequestParam(required = false) ClassStatus status,
                                              @RequestParam(required = false) String teacherId,
                                              @RequestParam(required = false) String roomId,
                                              @RequestParam(required = false) String subjectId,
                                              @RequestParam(defaultValue = "0") int page,
                                              @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.<PageDTO<ClassDTO>>builder()
                .result(classService.getClasses(q, status, teacherId, roomId, subjectId,
                        Pages.of(page, size, Sort.by(Sort.Direction.DESC, "startDate").and(Sort.by("name")))))
                .build();
    }

    @GetMapping("/classes/{classId}")
    ApiResponse<ClassDTO> getClass(@PathVariable String classId) {
        return ApiResponse.<ClassDTO>builder().result(classService.getClass(classId)).build();
    }

    @PutMapping("/classes/{classId}")
    ApiResponse<ClassDTO> updateClass(@PathVariable String classId, @RequestBody @Valid ClassUpdateRequest request) {
        return ApiResponse.<ClassDTO>builder().result(classService.updateClass(classId, request)).build();
    }

    @PostMapping("/classes/{classId}/close")
    ApiResponse<ClassDTO> closeClass(@PathVariable String classId) {
        return ApiResponse.<ClassDTO>builder().result(classService.closeClass(classId)).build();
    }

    /** The class's students; history=true also lists those who left or transferred out. */
    @GetMapping("/classes/{classId}/students")
    ApiResponse<List<EnrollmentDTO>> getClassStudents(@PathVariable String classId,
                                                      @RequestParam(defaultValue = "false") boolean history) {
        return ApiResponse.<List<EnrollmentDTO>>builder()
                .result(classService.getClassStudents(classId, history))
                .build();
    }

    @GetMapping("/timetable")
    ApiResponse<List<ScheduleEntryDTO>> getTimetable(@RequestParam(required = false) String roomId,
                                                     @RequestParam(required = false) String teacherId) {
        return ApiResponse.<List<ScheduleEntryDTO>>builder()
                .result(classService.getTimetable(roomId, teacherId))
                .build();
    }
}
