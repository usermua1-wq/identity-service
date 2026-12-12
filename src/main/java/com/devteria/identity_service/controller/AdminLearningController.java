package com.devteria.identity_service.controller;

import com.devteria.identity_service.dto.response.*;
import com.devteria.identity_service.service.ClassTestService;
import com.devteria.identity_service.service.CommentService;
import com.devteria.identity_service.service.HomeworkService;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.YearMonth;
import java.util.List;

/** Phase 5, Admin oversight: comments, homework and scores, read only (GET endpoints only). */
@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AdminLearningController {
    CommentService commentService;
    HomeworkService homeworkService;
    ClassTestService testService;

    private static <T> ApiResponse<T> ok(T result) {
        return ApiResponse.<T>builder().result(result).build();
    }

    @GetMapping("/sessions/{sessionId}/comments")
    ApiResponse<CommentSheetDTO> getSessionComments(@PathVariable String sessionId) {
        return ok(commentService.getSessionComments(sessionId));
    }

    @GetMapping("/classes/{classId}/monthly-comments")
    ApiResponse<CommentSheetDTO> getMonthly(@PathVariable String classId,
                                            @RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return ok(commentService.getMonthly(classId, month));
    }

    @GetMapping("/classes/{classId}/homework")
    ApiResponse<List<HomeworkDTO>> listHomework(@PathVariable String classId) {
        return ok(homeworkService.list(classId));
    }

    @GetMapping("/homework/{homeworkId}")
    ApiResponse<HomeworkDetailDTO> getHomework(@PathVariable String homeworkId) {
        return ok(homeworkService.get(homeworkId));
    }

    @GetMapping("/classes/{classId}/tests")
    ApiResponse<List<TestDTO>> listTests(@PathVariable String classId) {
        return ok(testService.list(classId));
    }

    @GetMapping("/tests/{testId}")
    ApiResponse<TestDetailDTO> getTest(@PathVariable String testId) {
        return ok(testService.get(testId));
    }

    @GetMapping("/students/{studentId}/comments")
    ApiResponse<List<CommentDTO>> getStudentComments(@PathVariable String studentId) {
        return ok(commentService.getForStudent(studentId));
    }

    @GetMapping("/students/{studentId}/scores")
    ApiResponse<List<StudentScoreDTO>> getStudentScores(@PathVariable String studentId) {
        return ok(testService.scoresForStudent(studentId));
    }
}
