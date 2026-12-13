package com.devteria.identity_service.controller;

import com.devteria.identity_service.dto.request.LevelRequest;
import com.devteria.identity_service.dto.request.NameRequest;
import com.devteria.identity_service.dto.request.SubjectRequest;
import com.devteria.identity_service.dto.request.RoomRequest;
import com.devteria.identity_service.dto.response.ApiResponse;
import com.devteria.identity_service.dto.response.LevelDTO;
import com.devteria.identity_service.dto.response.RoomDTO;
import com.devteria.identity_service.dto.response.SchoolDTO;
import com.devteria.identity_service.dto.response.SubjectDTO;
import com.devteria.identity_service.service.CatalogService;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** AD-03: subjects, levels and rooms; schools added beyond the spec. */
@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AdminCatalogController {
    CatalogService catalogService;

    @GetMapping("/subjects")
    ApiResponse<List<SubjectDTO>> getSubjects() {
        return ApiResponse.<List<SubjectDTO>>builder().result(catalogService.getSubjects()).build();
    }

    @PostMapping("/subjects")
    ApiResponse<SubjectDTO> createSubject(@RequestBody @Valid SubjectRequest request) {
        return ApiResponse.<SubjectDTO>builder().result(catalogService.createSubject(request)).build();
    }

    @PutMapping("/subjects/{id}")
    ApiResponse<SubjectDTO> updateSubject(@PathVariable String id, @RequestBody @Valid SubjectRequest request) {
        return ApiResponse.<SubjectDTO>builder().result(catalogService.updateSubject(id, request)).build();
    }

    @DeleteMapping("/subjects/{id}")
    ApiResponse<Void> deleteSubject(@PathVariable String id) {
        catalogService.deleteSubject(id);
        return ApiResponse.<Void>builder().build();
    }

    @GetMapping("/levels")
    ApiResponse<List<LevelDTO>> getLevels() {
        return ApiResponse.<List<LevelDTO>>builder().result(catalogService.getLevels()).build();
    }

    @PostMapping("/levels")
    ApiResponse<LevelDTO> createLevel(@RequestBody @Valid LevelRequest request) {
        return ApiResponse.<LevelDTO>builder().result(catalogService.createLevel(request)).build();
    }

    @PutMapping("/levels/{id}")
    ApiResponse<LevelDTO> updateLevel(@PathVariable String id, @RequestBody @Valid LevelRequest request) {
        return ApiResponse.<LevelDTO>builder().result(catalogService.updateLevel(id, request)).build();
    }

    @DeleteMapping("/levels/{id}")
    ApiResponse<Void> deleteLevel(@PathVariable String id) {
        catalogService.deleteLevel(id);
        return ApiResponse.<Void>builder().build();
    }

    @GetMapping("/schools")
    ApiResponse<List<SchoolDTO>> getSchools() {
        return ApiResponse.<List<SchoolDTO>>builder().result(catalogService.getSchools()).build();
    }

    @PostMapping("/schools")
    ApiResponse<SchoolDTO> createSchool(@RequestBody @Valid NameRequest request) {
        return ApiResponse.<SchoolDTO>builder().result(catalogService.createSchool(request)).build();
    }

    @PutMapping("/schools/{id}")
    ApiResponse<SchoolDTO> updateSchool(@PathVariable String id, @RequestBody @Valid NameRequest request) {
        return ApiResponse.<SchoolDTO>builder().result(catalogService.updateSchool(id, request)).build();
    }

    @DeleteMapping("/schools/{id}")
    ApiResponse<Void> deleteSchool(@PathVariable String id) {
        catalogService.deleteSchool(id);
        return ApiResponse.<Void>builder().build();
    }

    @GetMapping("/rooms")
    ApiResponse<List<RoomDTO>> getRooms() {
        return ApiResponse.<List<RoomDTO>>builder().result(catalogService.getRooms()).build();
    }

    @PostMapping("/rooms")
    ApiResponse<RoomDTO> createRoom(@RequestBody @Valid RoomRequest request) {
        return ApiResponse.<RoomDTO>builder().result(catalogService.createRoom(request)).build();
    }

    @PutMapping("/rooms/{id}")
    ApiResponse<RoomDTO> updateRoom(@PathVariable String id, @RequestBody @Valid RoomRequest request) {
        return ApiResponse.<RoomDTO>builder().result(catalogService.updateRoom(id, request)).build();
    }

    @DeleteMapping("/rooms/{id}")
    ApiResponse<Void> deleteRoom(@PathVariable String id) {
        catalogService.deleteRoom(id);
        return ApiResponse.<Void>builder().build();
    }
}
