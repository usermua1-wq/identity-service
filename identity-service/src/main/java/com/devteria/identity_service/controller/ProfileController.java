package com.devteria.identity_service.controller;

import com.devteria.identity_service.dto.request.ChangePasswordRequest;
import com.devteria.identity_service.dto.request.UserUpdateRequest;
import com.devteria.identity_service.dto.response.ApiResponse;
import com.devteria.identity_service.dto.response.UserDTO;
import com.devteria.identity_service.service.ProfileService;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.web.bind.annotation.*;

/** The logged-in user's own profile and password, for every role. */
@RestController
@RequestMapping("/me")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ProfileController {
    ProfileService profileService;

    @GetMapping
    ApiResponse<UserDTO> getMyProfile() {
        return ApiResponse.<UserDTO>builder()
                .result(profileService.getMyProfile())
                .build();
    }

    @PutMapping
    ApiResponse<UserDTO> updateMyProfile(@RequestBody @Valid UserUpdateRequest request) {
        return ApiResponse.<UserDTO>builder()
                .result(profileService.updateMyProfile(request))
                .build();
    }

    @PostMapping("/change-password")
    ApiResponse<Void> changeMyPassword(@RequestBody @Valid ChangePasswordRequest request) {
        profileService.changeMyPassword(request);
        return ApiResponse.<Void>builder().build();
    }
}
