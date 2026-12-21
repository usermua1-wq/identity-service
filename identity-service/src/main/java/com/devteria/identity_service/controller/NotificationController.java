package com.devteria.identity_service.controller;

import com.devteria.identity_service.dto.response.ApiResponse;
import com.devteria.identity_service.dto.response.NotificationDTO;
import com.devteria.identity_service.dto.response.PageDTO;
import com.devteria.identity_service.service.NotificationService;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** The logged-in user's own in-web alerts, for every role. */
@RestController
@RequestMapping("/me/notifications")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class NotificationController {
    NotificationService notificationService;

    @GetMapping
    ApiResponse<PageDTO<NotificationDTO>> getMine(@RequestParam(defaultValue = "0") int page,
                                                  @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.<PageDTO<NotificationDTO>>builder()
                .result(notificationService.getMine(Pages.of(page, size, Sort.unsorted())))
                .build();
    }

    @GetMapping("/unread-count")
    ApiResponse<Map<String, Long>> unreadCount() {
        return ApiResponse.<Map<String, Long>>builder()
                .result(Map.of("unread", notificationService.countUnread()))
                .build();
    }

    @PostMapping("/{id}/read")
    ApiResponse<NotificationDTO> markRead(@PathVariable Long id) {
        return ApiResponse.<NotificationDTO>builder().result(notificationService.markRead(id)).build();
    }

    @PostMapping("/read-all")
    ApiResponse<Void> markAllRead() {
        notificationService.markAllRead();
        return ApiResponse.<Void>builder().build();
    }
}
