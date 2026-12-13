package com.devteria.identity_service.controller;

import com.devteria.identity_service.dto.request.FamilyAccountRequest;
import com.devteria.identity_service.dto.request.LinkAccountRequest;
import com.devteria.identity_service.dto.request.StudentRequest;
import com.devteria.identity_service.dto.response.*;
import com.devteria.identity_service.enums.StudentStatus;
import com.devteria.identity_service.enums.SubjectGrade;
import com.devteria.identity_service.service.StudentService;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** AD-07: students; AD-02: their FAMILY accounts. */
@RestController
@RequestMapping("/admin/students")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AdminStudentController {
    StudentService studentService;

    @PostMapping
    ApiResponse<StudentDTO> createStudent(@RequestBody @Valid StudentRequest request) {
        return ApiResponse.<StudentDTO>builder().result(studentService.createStudent(request)).build();
    }

    @GetMapping
    ApiResponse<PageDTO<StudentDTO>> getStudents(@RequestParam(required = false) String q,
                                                 @RequestParam(required = false) StudentStatus status,
                                                 @RequestParam(required = false) String levelId,
                                                 @RequestParam(required = false) SubjectGrade levelGrade,
                                                 @RequestParam(required = false) String schoolId,
                                                 @RequestParam(required = false) Integer birthYear,
                                                 @RequestParam(defaultValue = "0") int page,
                                                 @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.<PageDTO<StudentDTO>>builder()
                .result(studentService.getStudents(q, status, levelId, levelGrade, schoolId, birthYear,
                        Pages.of(page, size, Sort.by("fullName"))))
                .build();
    }

    @GetMapping("/{studentId}")
    ApiResponse<StudentDTO> getStudent(@PathVariable String studentId) {
        return ApiResponse.<StudentDTO>builder().result(studentService.getStudent(studentId)).build();
    }

    @PutMapping("/{studentId}")
    ApiResponse<StudentDTO> updateStudent(@PathVariable String studentId, @RequestBody @Valid StudentRequest request) {
        return ApiResponse.<StudentDTO>builder().result(studentService.updateStudent(studentId, request)).build();
    }

    @GetMapping("/{studentId}/enrollments")
    ApiResponse<List<EnrollmentDTO>> getEnrollments(@PathVariable String studentId) {
        return ApiResponse.<List<EnrollmentDTO>>builder().result(studentService.getEnrollments(studentId)).build();
    }

    @GetMapping("/{studentId}/accounts")
    ApiResponse<List<UserDTO>> getLinkedAccounts(@PathVariable String studentId) {
        return ApiResponse.<List<UserDTO>>builder().result(studentService.getLinkedAccounts(studentId)).build();
    }

    @GetMapping("/{studentId}/account-suggestions")
    ApiResponse<List<UserDTO>> suggestAccounts(@PathVariable String studentId) {
        return ApiResponse.<List<UserDTO>>builder().result(studentService.suggestAccounts(studentId)).build();
    }

    @PostMapping("/{studentId}/accounts")
    ApiResponse<UserDTO> linkAccount(@PathVariable String studentId, @RequestBody @Valid LinkAccountRequest request) {
        return ApiResponse.<UserDTO>builder().result(studentService.linkAccount(studentId, request.userId())).build();
    }

    @PostMapping("/{studentId}/accounts/new")
    ApiResponse<UserCredentialDTO> createFamilyAccount(@PathVariable String studentId,
                                                       @RequestBody(required = false) FamilyAccountRequest request) {
        return ApiResponse.<UserCredentialDTO>builder()
                .result(studentService.createFamilyAccount(studentId, request))
                .build();
    }

    @DeleteMapping("/{studentId}/accounts/{userId}")
    ApiResponse<Void> unlinkAccount(@PathVariable String studentId, @PathVariable String userId) {
        studentService.unlinkAccount(studentId, userId);
        return ApiResponse.<Void>builder().build();
    }
}
