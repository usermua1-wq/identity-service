package com.devteria.identity_service.controller;

import com.devteria.identity_service.dto.request.*;
import com.devteria.identity_service.dto.response.*;
import com.devteria.identity_service.service.ClassTestService;
import com.devteria.identity_service.service.CommentService;
import com.devteria.identity_service.service.HomeworkService;
import com.devteria.identity_service.service.LearningStatsService;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.YearMonth;
import java.util.List;

/** GV-06/07/08/11. URL rule /teacher/** and @PreAuthorize on the services both require TEACHER. */
@RestController
@RequestMapping("/teacher")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class TeacherLearningController {
    CommentService commentService;
    HomeworkService homeworkService;
    ClassTestService testService;
    LearningStatsService statsService;

    private static <T> ApiResponse<T> ok(T result) {
        return ApiResponse.<T>builder().result(result).build();
    }

    // ----- GV-06 -----

    @GetMapping("/sessions/{sessionId}/comments")
    ApiResponse<CommentSheetDTO> getSessionComments(@PathVariable String sessionId) {
        return ok(commentService.getSessionComments(sessionId));
    }

    @PutMapping("/sessions/{sessionId}/comments")
    ApiResponse<CommentSheetDTO> saveSessionComments(@PathVariable String sessionId,
                                                     @RequestBody @Valid CommentsRequest request) {
        return ok(commentService.saveSessionComments(sessionId, request));
    }

    @GetMapping("/classes/{classId}/monthly-comments")
    ApiResponse<CommentSheetDTO> getMonthly(@PathVariable String classId,
                                            @RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return ok(commentService.getMonthly(classId, month));
    }

    @PutMapping("/classes/{classId}/monthly-comments")
    ApiResponse<CommentSheetDTO> saveMonthly(@PathVariable String classId,
                                             @RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth month,
                                             @RequestBody @Valid CommentsRequest request) {
        return ok(commentService.saveMonthly(classId, month, request));
    }

    // ----- GV-07 -----

    @GetMapping("/classes/{classId}/homework")
    ApiResponse<List<HomeworkDTO>> listHomework(@PathVariable String classId) {
        return ok(homeworkService.list(classId));
    }

    @PostMapping("/classes/{classId}/homework")
    ApiResponse<HomeworkDTO> createHomework(@PathVariable String classId, @RequestBody @Valid HomeworkRequest request) {
        return ok(homeworkService.create(classId, request));
    }

    @GetMapping("/homework/{homeworkId}")
    ApiResponse<HomeworkDetailDTO> getHomework(@PathVariable String homeworkId) {
        return ok(homeworkService.get(homeworkId));
    }

    @PutMapping("/homework/{homeworkId}")
    ApiResponse<HomeworkDTO> updateHomework(@PathVariable String homeworkId, @RequestBody @Valid HomeworkRequest request) {
        return ok(homeworkService.update(homeworkId, request));
    }

    @DeleteMapping("/homework/{homeworkId}")
    ApiResponse<Void> deleteHomework(@PathVariable String homeworkId) {
        homeworkService.delete(homeworkId);
        return ApiResponse.<Void>builder().build();
    }

    @PutMapping("/homework/{homeworkId}/results")
    ApiResponse<HomeworkDetailDTO> markHomework(@PathVariable String homeworkId,
                                                @RequestBody @Valid HomeworkMarkRequest request) {
        return ok(homeworkService.mark(homeworkId, request));
    }

    // ----- GV-08 -----

    @GetMapping("/classes/{classId}/tests")
    ApiResponse<List<TestDTO>> listTests(@PathVariable String classId) {
        return ok(testService.list(classId));
    }

    @PostMapping("/classes/{classId}/tests")
    ApiResponse<TestDTO> createTest(@PathVariable String classId, @RequestBody @Valid TestRequest request) {
        return ok(testService.create(classId, request));
    }

    @GetMapping("/tests/{testId}")
    ApiResponse<TestDetailDTO> getTest(@PathVariable String testId) {
        return ok(testService.get(testId));
    }

    @PutMapping("/tests/{testId}")
    ApiResponse<TestDTO> updateTest(@PathVariable String testId, @RequestBody @Valid TestRequest request) {
        return ok(testService.update(testId, request));
    }

    @DeleteMapping("/tests/{testId}")
    ApiResponse<Void> deleteTest(@PathVariable String testId) {
        testService.delete(testId);
        return ApiResponse.<Void>builder().build();
    }

    @PutMapping("/tests/{testId}/scores")
    ApiResponse<TestDetailDTO> saveScores(@PathVariable String testId, @RequestBody @Valid ScoresRequest request) {
        return ok(testService.saveScores(testId, request));
    }

    @PostMapping("/tests/{testId}/publish")
    ApiResponse<TestDetailDTO> publish(@PathVariable String testId) {
        return ok(testService.publish(testId));
    }

    // ----- GV-11 -----

    @GetMapping("/classes/{classId}/stats")
    ApiResponse<ClassStatsDTO> stats(@PathVariable String classId,
                                     @RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return ok(statsService.classStats(classId, month));
    }
}
