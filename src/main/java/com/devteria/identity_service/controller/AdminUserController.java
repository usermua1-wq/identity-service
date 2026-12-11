package com.devteria.identity_service.controller;

import com.devteria.identity_service.dto.request.UserCreationRequest;
import com.devteria.identity_service.dto.request.UserUpdateRequest;
import com.devteria.identity_service.dto.response.ApiResponse;
import com.devteria.identity_service.dto.response.PageDTO;
import com.devteria.identity_service.dto.response.UserCredentialDTO;
import com.devteria.identity_service.dto.response.UserDTO;
import com.devteria.identity_service.enums.Role;
import com.devteria.identity_service.enums.UserStatus;
import com.devteria.identity_service.service.UserService;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.*;

/** AD-01. URL rule /admin/** and @PreAuthorize on UserService both require ADMIN. */
@RestController
@RequestMapping("/admin/users")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AdminUserController {
    private static final int MAX_PAGE_SIZE = 100;

    UserService userService;

    @PostMapping
    ApiResponse<UserCredentialDTO> createUser(@RequestBody @Valid UserCreationRequest request) {
        return ApiResponse.<UserCredentialDTO>builder()
                .result(userService.createUser(request))
                .build();
    }

    @GetMapping
    ApiResponse<PageDTO<UserDTO>> getUsers(@RequestParam(required = false) Role role,
                                           @RequestParam(required = false) UserStatus status,
                                           @RequestParam(required = false) String q,
                                           @RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "20") int size) {
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        return ApiResponse.<PageDTO<UserDTO>>builder()
                .result(userService.getUsers(role, status, q, pageable))
                .build();
    }

    @GetMapping("/{userId}")
    ApiResponse<UserDTO> getUser(@PathVariable String userId) {
        return ApiResponse.<UserDTO>builder()
                .result(userService.getUser(userId))
                .build();
    }

    @PutMapping("/{userId}")
    ApiResponse<UserDTO> updateUser(@PathVariable String userId, @RequestBody @Valid UserUpdateRequest request) {
        return ApiResponse.<UserDTO>builder()
                .result(userService.updateUser(userId, request))
                .build();
    }

    @PostMapping("/{userId}/lock")
    ApiResponse<UserDTO> lockUser(@PathVariable String userId) {
        return ApiResponse.<UserDTO>builder()
                .result(userService.lockUser(userId))
                .build();
    }

    @PostMapping("/{userId}/unlock")
    ApiResponse<UserDTO> unlockUser(@PathVariable String userId) {
        return ApiResponse.<UserDTO>builder()
                .result(userService.unlockUser(userId))
                .build();
    }

    @PostMapping("/{userId}/reset-password")
    ApiResponse<UserCredentialDTO> resetPassword(@PathVariable String userId) {
        return ApiResponse.<UserCredentialDTO>builder()
                .result(userService.resetPassword(userId))
                .build();
    }
}
