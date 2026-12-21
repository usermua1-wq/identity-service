package com.devteria.identity_service.controller;

import com.devteria.identity_service.dto.response.*;
import com.devteria.identity_service.service.FamilyLearningService;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.YearMonth;
import java.util.List;

/** PH-07. URL rule /family/** and @PreAuthorize on the service both require FAMILY. */
@RestController
@RequestMapping("/family/students/{studentId}")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class FamilyLearningController {
    FamilyLearningService learningService;

    private static <T> ApiResponse<T> ok(T result) {
        return ApiResponse.<T>builder().result(result).build();
    }

    @GetMapping("/comments")
    ApiResponse<List<CommentDTO>> comments(@PathVariable String studentId) {
        return ok(learningService.comments(studentId));
    }

    @GetMapping("/homework")
    ApiResponse<List<StudentHomeworkDTO>> homework(@PathVariable String studentId) {
        return ok(learningService.homework(studentId));
    }

    /** BR-09: published scores only, oldest first (the progress chart). */
    @GetMapping("/scores")
    ApiResponse<List<StudentScoreDTO>> scores(@PathVariable String studentId) {
        return ok(learningService.scores(studentId));
    }

    @GetMapping("/journal")
    ApiResponse<List<JournalEntryDTO>> journal(@PathVariable String studentId,
                                               @RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return ok(learningService.journal(studentId, month));
    }
}
