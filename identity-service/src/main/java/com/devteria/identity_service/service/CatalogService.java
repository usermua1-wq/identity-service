package com.devteria.identity_service.service;

import com.devteria.identity_service.dto.request.LevelRequest;
import com.devteria.identity_service.dto.request.NameRequest;
import com.devteria.identity_service.dto.request.SubjectRequest;
import com.devteria.identity_service.dto.request.RoomRequest;
import com.devteria.identity_service.dto.response.LevelDTO;
import com.devteria.identity_service.dto.response.RoomDTO;
import com.devteria.identity_service.dto.response.SchoolDTO;
import com.devteria.identity_service.dto.response.SubjectDTO;
import com.devteria.identity_service.entity.Level;
import com.devteria.identity_service.entity.Room;
import com.devteria.identity_service.entity.School;
import com.devteria.identity_service.entity.Subject;
import com.devteria.identity_service.enums.AuditAction;
import com.devteria.identity_service.exception.AppException;
import com.devteria.identity_service.exception.ErrorCode;
import com.devteria.identity_service.repository.ClassRepository;
import com.devteria.identity_service.repository.LevelRepository;
import com.devteria.identity_service.repository.RoomRepository;
import com.devteria.identity_service.repository.SchoolRepository;
import com.devteria.identity_service.repository.StudentRepository;
import com.devteria.identity_service.repository.SubjectRepository;
import com.devteria.identity_service.repository.TeacherRepository;
import com.devteria.identity_service.service.AuditSnapshots.LevelSnapshot;
import com.devteria.identity_service.service.AuditSnapshots.RoomSnapshot;
import com.devteria.identity_service.service.AuditSnapshots.SchoolSnapshot;
import com.devteria.identity_service.service.AuditSnapshots.SubjectSnapshot;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigInteger;
import java.text.Collator;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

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

    private static final Collator VIETNAMESE = Collator.getInstance(Locale.forLanguageTag("vi"));
    private static final String DIGIT_BOUNDARY = "(?<=\\D)(?=\\d)|(?<=\\d)(?=\\D)";

    /** Compares names with their numbers as numbers, so "Lớp 6" comes before "Lớp 10". */
    static final Comparator<String> NATURAL = (a, b) -> {
        String[] x = a.split(DIGIT_BOUNDARY);
        String[] y = b.split(DIGIT_BOUNDARY);
        for (int i = 0; i < Math.min(x.length, y.length); i++) {
            boolean digits = !x[i].isEmpty() && !y[i].isEmpty()
                    && Character.isDigit(x[i].charAt(0)) && Character.isDigit(y[i].charAt(0));
            int c = digits ? new BigInteger(x[i]).compareTo(new BigInteger(y[i])) : VIETNAMESE.compare(x[i], y[i]);
            if (c != 0) return c;
        }
        return Integer.compare(x.length, y.length);
    };

    SubjectRepository subjectRepository;
    LevelRepository levelRepository;
    RoomRepository roomRepository;
    ClassRepository classRepository;
    TeacherRepository teacherRepository;
    StudentRepository studentRepository;
    SchoolRepository schoolRepository;
    AuditService auditService;
    RowLocks rowLocks;

    // ----- Subjects -----

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    @Transactional(readOnly = true)
    public List<SubjectDTO> getSubjects() {
        return subjectRepository.findAll(BY_NAME).stream().map(SubjectDTO::of).toList();
    }

    @Transactional
    public SubjectDTO createSubject(SubjectRequest request) {
        String name = request.name().trim();
        if (subjectRepository.existsByNameIgnoreCaseAndGrade(name, request.grade())) {
            throw new AppException(ErrorCode.NAME_EXISTED);
        }
        Subject subject = subjectRepository.save(Subject.builder().name(name).grade(request.grade()).build());
        auditService.record(AuditAction.CREATE, AuditService.SUBJECTS_TABLE, subject.getId(), null,
                SubjectSnapshot.of(subject));
        return SubjectDTO.of(subject);
    }

    @Transactional
    public SubjectDTO updateSubject(String id, SubjectRequest request) {
        Subject subject = findSubject(id);
        String name = request.name().trim();
        if (subjectRepository.existsByNameIgnoreCaseAndGradeAndIdNot(name, request.grade(), id)) {
            throw new AppException(ErrorCode.NAME_EXISTED);
        }
        SubjectSnapshot before = SubjectSnapshot.of(subject);
        subject.setName(name);
        subject.setGrade(request.grade());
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

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    @Transactional(readOnly = true)
    public List<LevelDTO> getLevels() {
        return levelRepository.findAll().stream().map(LevelDTO::of)
                .sorted(Comparator.comparing(LevelDTO::name, NATURAL)).toList();
    }

    @Transactional
    public LevelDTO createLevel(LevelRequest request) {
        String name = request.name().trim();
        if (levelRepository.existsByNameIgnoreCase(name)) {
            throw new AppException(ErrorCode.NAME_EXISTED);
        }
        Level level = levelRepository.save(Level.builder().name(name).grade(request.grade()).build());
        auditService.record(AuditAction.CREATE, AuditService.LEVELS_TABLE, level.getId(), null, LevelSnapshot.of(level));
        return LevelDTO.of(level);
    }

    @Transactional
    public LevelDTO updateLevel(String id, LevelRequest request) {
        Level level = findLevel(id);
        String name = request.name().trim();
        if (levelRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new AppException(ErrorCode.NAME_EXISTED);
        }
        LevelSnapshot before = LevelSnapshot.of(level);
        level.setName(name);
        level.setGrade(request.grade());
        levelRepository.save(level);
        auditService.record(AuditAction.UPDATE, AuditService.LEVELS_TABLE, id, before, LevelSnapshot.of(level));
        return LevelDTO.of(level);
    }

    @Transactional
    public void deleteLevel(String id) {
        Level level = findLevel(id);
        if (classRepository.existsByLevelId(id) || studentRepository.existsByLevelId(id)) {
            throw new AppException(ErrorCode.IN_USE);
        }
        levelRepository.delete(level);
        auditService.record(AuditAction.DELETE, AuditService.LEVELS_TABLE, id, LevelSnapshot.of(level), null);
    }

    // ----- Schools (added beyond the spec, 2026-12-13) -----

    @Transactional(readOnly = true)
    public List<SchoolDTO> getSchools() {
        return schoolRepository.findAll(BY_NAME).stream().map(SchoolDTO::of).toList();
    }

    @Transactional
    public SchoolDTO createSchool(NameRequest request) {
        String name = request.name().trim();
        if (schoolRepository.existsByNameIgnoreCase(name)) {
            throw new AppException(ErrorCode.NAME_EXISTED);
        }
        School school = schoolRepository.save(School.builder().name(name).build());
        auditService.record(AuditAction.CREATE, AuditService.SCHOOLS_TABLE, school.getId(), null,
                SchoolSnapshot.of(school));
        return SchoolDTO.of(school);
    }

    @Transactional
    public SchoolDTO updateSchool(String id, NameRequest request) {
        School school = findSchool(id);
        String name = request.name().trim();
        if (schoolRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new AppException(ErrorCode.NAME_EXISTED);
        }
        SchoolSnapshot before = SchoolSnapshot.of(school);
        school.setName(name);
        schoolRepository.save(school);
        auditService.record(AuditAction.UPDATE, AuditService.SCHOOLS_TABLE, id, before, SchoolSnapshot.of(school));
        return SchoolDTO.of(school);
    }

    @Transactional
    public void deleteSchool(String id) {
        School school = findSchool(id);
        if (studentRepository.existsBySchoolId(id)) {
            throw new AppException(ErrorCode.IN_USE);
        }
        schoolRepository.delete(school);
        auditService.record(AuditAction.DELETE, AuditService.SCHOOLS_TABLE, id, SchoolSnapshot.of(school), null);
    }

    private School findSchool(String id) {
        return schoolRepository.findById(id).orElseThrow(() -> new AppException(ErrorCode.SCHOOL_NOT_FOUND));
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
        // Classes are opened under the same lock, so none can grow past the new capacity meanwhile.
        Room room = rowLocks.lock(Room.class, id).orElseThrow(() -> new AppException(ErrorCode.ROOM_NOT_FOUND));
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
