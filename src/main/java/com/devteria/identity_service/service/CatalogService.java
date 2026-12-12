package com.devteria.identity_service.service;

import com.devteria.identity_service.dto.request.NameRequest;
import com.devteria.identity_service.dto.request.RoomRequest;
import com.devteria.identity_service.dto.response.LevelDTO;
import com.devteria.identity_service.dto.response.RoomDTO;
import com.devteria.identity_service.dto.response.SubjectDTO;
import com.devteria.identity_service.entity.Level;
import com.devteria.identity_service.entity.Room;
import com.devteria.identity_service.entity.Subject;
import com.devteria.identity_service.enums.AuditAction;
import com.devteria.identity_service.exception.AppException;
import com.devteria.identity_service.exception.ErrorCode;
import com.devteria.identity_service.repository.ClassRepository;
import com.devteria.identity_service.repository.LevelRepository;
import com.devteria.identity_service.repository.RoomRepository;
import com.devteria.identity_service.repository.SubjectRepository;
import com.devteria.identity_service.repository.TeacherRepository;
import com.devteria.identity_service.service.AuditSnapshots.LevelSnapshot;
import com.devteria.identity_service.service.AuditSnapshots.RoomSnapshot;
import com.devteria.identity_service.service.AuditSnapshots.SubjectSnapshot;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * AD-03: subjects, levels and rooms. The Admin manages them; teachers may read subjects and rooms.
 * A row that a class or a teacher uses can't be deleted.
 */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@PreAuthorize("hasRole('ADMIN')")
public class CatalogService {
    private static final Sort BY_NAME = Sort.by("name");

    SubjectRepository subjectRepository;
    LevelRepository levelRepository;
    RoomRepository roomRepository;
    ClassRepository classRepository;
    TeacherRepository teacherRepository;
    AuditService auditService;

    // ----- Subjects -----

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    @Transactional(readOnly = true)
    public List<SubjectDTO> getSubjects() {
        return subjectRepository.findAll(BY_NAME).stream().map(SubjectDTO::of).toList();
    }

    @Transactional
    public SubjectDTO createSubject(NameRequest request) {
        String name = request.name().trim();
        if (subjectRepository.existsByNameIgnoreCase(name)) {
            throw new AppException(ErrorCode.NAME_EXISTED);
        }
        Subject subject = subjectRepository.save(Subject.builder().name(name).build());
        auditService.record(AuditAction.CREATE, AuditService.SUBJECTS_TABLE, subject.getId(), null,
                SubjectSnapshot.of(subject));
        return SubjectDTO.of(subject);
    }

    @Transactional
    public SubjectDTO updateSubject(String id, NameRequest request) {
        Subject subject = findSubject(id);
        String name = request.name().trim();
        if (subjectRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new AppException(ErrorCode.NAME_EXISTED);
        }
        SubjectSnapshot before = SubjectSnapshot.of(subject);
        subject.setName(name);
        subjectRepository.save(subject);
        auditService.record(AuditAction.UPDATE, AuditService.SUBJECTS_TABLE, id, before, SubjectSnapshot.of(subject));
        return SubjectDTO.of(subject);
    }

    @Transactional
    public void deleteSubject(String id) {
        Subject subject = findSubject(id);
        if (classRepository.existsBySubjectId(id) || teacherRepository.existsBySubjectId(id)) {
            throw new AppException(ErrorCode.IN_USE);
        }
        subjectRepository.delete(subject);
        auditService.record(AuditAction.DELETE, AuditService.SUBJECTS_TABLE, id, SubjectSnapshot.of(subject), null);
    }

    // ----- Levels -----

    @Transactional(readOnly = true)
    public List<LevelDTO> getLevels() {
        return levelRepository.findAll(BY_NAME).stream().map(LevelDTO::of).toList();
    }

    @Transactional
    public LevelDTO createLevel(NameRequest request) {
        String name = request.name().trim();
        if (levelRepository.existsByNameIgnoreCase(name)) {
            throw new AppException(ErrorCode.NAME_EXISTED);
        }
        Level level = levelRepository.save(Level.builder().name(name).build());
        auditService.record(AuditAction.CREATE, AuditService.LEVELS_TABLE, level.getId(), null, LevelSnapshot.of(level));
        return LevelDTO.of(level);
    }

    @Transactional
    public LevelDTO updateLevel(String id, NameRequest request) {
        Level level = findLevel(id);
        String name = request.name().trim();
        if (levelRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new AppException(ErrorCode.NAME_EXISTED);
        }
        LevelSnapshot before = LevelSnapshot.of(level);
        level.setName(name);
        levelRepository.save(level);
        auditService.record(AuditAction.UPDATE, AuditService.LEVELS_TABLE, id, before, LevelSnapshot.of(level));
        return LevelDTO.of(level);
    }

    @Transactional
    public void deleteLevel(String id) {
        Level level = findLevel(id);
        if (classRepository.existsByLevelId(id)) {
            throw new AppException(ErrorCode.IN_USE);
        }
        levelRepository.delete(level);
        auditService.record(AuditAction.DELETE, AuditService.LEVELS_TABLE, id, LevelSnapshot.of(level), null);
    }

    // ----- Rooms -----

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    @Transactional(readOnly = true)
    public List<RoomDTO> getRooms() {
        return roomRepository.findAll(BY_NAME).stream().map(RoomDTO::of).toList();
    }

    @Transactional
    public RoomDTO createRoom(RoomRequest request) {
        String name = request.name().trim();
        if (roomRepository.existsByNameIgnoreCase(name)) {
            throw new AppException(ErrorCode.NAME_EXISTED);
        }
        Room room = roomRepository.save(Room.builder().name(name).capacity(request.capacity()).build());
        auditService.record(AuditAction.CREATE, AuditService.ROOMS_TABLE, room.getId(), null, RoomSnapshot.of(room));
        return RoomDTO.of(room);
    }

    @Transactional
    public RoomDTO updateRoom(String id, RoomRequest request) {
        Room room = findRoom(id);
        String name = request.name().trim();
        if (roomRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new AppException(ErrorCode.NAME_EXISTED);
        }
        if (request.capacity() < classRepository.findLargestOpenClassSize(id)) {
            throw new AppException(ErrorCode.ROOM_CAPACITY_TOO_SMALL);
        }
        RoomSnapshot before = RoomSnapshot.of(room);
        room.setName(name);
        room.setCapacity(request.capacity());
        roomRepository.save(room);
        auditService.record(AuditAction.UPDATE, AuditService.ROOMS_TABLE, id, before, RoomSnapshot.of(room));
        return RoomDTO.of(room);
    }

    @Transactional
    public void deleteRoom(String id) {
        Room room = findRoom(id);
        if (classRepository.existsByRoomId(id)) {
            throw new AppException(ErrorCode.IN_USE);
        }
        roomRepository.delete(room);
        auditService.record(AuditAction.DELETE, AuditService.ROOMS_TABLE, id, RoomSnapshot.of(room), null);
    }

    private Subject findSubject(String id) {
        return subjectRepository.findById(id).orElseThrow(() -> new AppException(ErrorCode.SUBJECT_NOT_FOUND));
    }

    private Level findLevel(String id) {
        return levelRepository.findById(id).orElseThrow(() -> new AppException(ErrorCode.LEVEL_NOT_FOUND));
    }

    private Room findRoom(String id) {
        return roomRepository.findById(id).orElseThrow(() -> new AppException(ErrorCode.ROOM_NOT_FOUND));
    }
}
