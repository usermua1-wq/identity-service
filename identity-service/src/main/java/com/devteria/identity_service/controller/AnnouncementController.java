package com.devteria.identity_service.controller;

import com.devteria.identity_service.dto.request.AnnouncementRequest;
import com.devteria.identity_service.dto.response.AnnouncementDTO;
import com.devteria.identity_service.dto.response.AnnouncementDetailDTO;
import com.devteria.identity_service.dto.response.ApiResponse;
import com.devteria.identity_service.dto.response.PageDTO;
import com.devteria.identity_service.dto.response.ReceivedAnnouncementDTO;
import com.devteria.identity_service.service.AnnouncementService;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.*;

/**
 * AD-11 under /admin/announcements, GV-09 under /teacher/announcements (the same service; a teacher only to their own
 * classes), PH-09 under /me/announcements for every recipient.
 */
@RestController
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AnnouncementController {
    AnnouncementService announcementService;

    @GetMapping({"/admin/announcements", "/teacher/announcements"})
    ApiResponse<PageDTO<AnnouncementDTO>> list(@RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "20") int size) {
        return ok(announcementService.list(Pages.of(page, size, Sort.unsorted())));
    }

    @PostMapping({"/admin/announcements", "/teacher/announcements"})
    ApiResponse<AnnouncementDTO> create(@RequestBody @Valid AnnouncementRequest request) {
        return ok(announcementService.create(request));
    }

    @GetMapping({"/admin/announcements/{id}", "/teacher/announcements/{id}"})
    ApiResponse<AnnouncementDetailDTO> get(@PathVariable String id) {
        return ok(announcementService.get(id));
    }

    @PostMapping({"/admin/announcements/{id}/cancel", "/teacher/announcements/{id}/cancel"})
    ApiResponse<AnnouncementDTO> cancel(@PathVariable String id) {
        return ok(announcementService.cancel(id));
    }

    @GetMapping("/me/announcements")
    ApiResponse<PageDTO<ReceivedAnnouncementDTO>> mine(@RequestParam(defaultValue = "0") int page,
                                                       @RequestParam(defaultValue = "20") int size) {
        return ok(announcementService.mine(Pages.of(page, size, Sort.unsorted())));
    }

    @PostMapping("/me/announcements/{id}/read")
    ApiResponse<ReceivedAnnouncementDTO> read(@PathVariable String id) {
        return ok(announcementService.markRead(id));
    }

    @PostMapping("/me/announcements/{id}/ack")
    ApiResponse<ReceivedAnnouncementDTO> ack(@PathVariable String id) {
        return ok(announcementService.acknowledge(id));
    }

    private static <T> ApiResponse<T> ok(T result) {
        return ApiResponse.<T>builder().result(result).build();
    }
}
