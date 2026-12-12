package com.devteria.identity_service.controller;

import com.devteria.identity_service.dto.request.ConversationRequest;
import com.devteria.identity_service.dto.request.MessageRequest;
import com.devteria.identity_service.dto.response.*;
import com.devteria.identity_service.service.MessageService;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** GV-10 / PH-10: the logged-in user's conversations (BR-15 in MessageService). */
@RestController
@RequestMapping("/me")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class MessageController {
    MessageService messageService;

    @GetMapping("/contacts")
    ApiResponse<List<ContactDTO>> contacts() {
        return ok(messageService.contacts());
    }

    @GetMapping("/conversations")
    ApiResponse<List<ConversationDTO>> conversations() {
        return ok(messageService.conversations());
    }

    @GetMapping("/conversations/unread-count")
    ApiResponse<Map<String, Long>> unread() {
        return ok(Map.of("unread", messageService.countUnread()));
    }

    @PostMapping("/conversations")
    ApiResponse<ConversationDTO> open(@RequestBody @Valid ConversationRequest request) {
        return ok(messageService.open(request));
    }

    @GetMapping("/conversations/{id}/messages")
    ApiResponse<PageDTO<MessageDTO>> messages(@PathVariable String id, @RequestParam(defaultValue = "0") int page,
                                              @RequestParam(defaultValue = "50") int size) {
        return ok(messageService.messages(id, Pages.of(page, size, Sort.unsorted())));
    }

    @PostMapping("/conversations/{id}/messages")
    ApiResponse<MessageDTO> send(@PathVariable String id, @RequestBody @Valid MessageRequest request) {
        return ok(messageService.send(id, request));
    }

    private static <T> ApiResponse<T> ok(T result) {
        return ApiResponse.<T>builder().result(result).build();
    }
}
