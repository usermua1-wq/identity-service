package com.devteria.identity_service.service;

import com.devteria.identity_service.dto.request.AnnouncementRequest;
import com.devteria.identity_service.dto.response.AnnouncementDTO;
import com.devteria.identity_service.dto.response.AnnouncementDetailDTO;
import com.devteria.identity_service.dto.response.PageDTO;
import com.devteria.identity_service.dto.response.ReceivedAnnouncementDTO;
import com.devteria.identity_service.entity.Announcement;
import com.devteria.identity_service.entity.AnnouncementRecipient;
import com.devteria.identity_service.entity.Clazz;
import com.devteria.identity_service.entity.User;
import com.devteria.identity_service.enums.*;
import com.devteria.identity_service.exception.AppException;
import com.devteria.identity_service.exception.ErrorCode;
import com.devteria.identity_service.repository.*;
import com.devteria.identity_service.security.CurrentUserProvider;
import com.devteria.identity_service.service.AuditSnapshots.AnnouncementSnapshot;
import com.devteria.identity_service.util.Texts;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.util.*;

/**
 * AD-11 (Admin: whole center, a class, a subject, families who owe), GV-09 (a teacher: one of their own classes, never
 * the debtors list), PH-09 (recipients read and confirm). Recipients are fixed when the announcement is sent, each gets
 * a notification in the notification center (and an email when that is on), and the read rate counts those rows.
 * Class and subject announcements go to families of students currently in the class (trial, studying, on hold); a
 * student who left gets none. The debtors list includes students who left but still owe.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AnnouncementService {
    AnnouncementRepository announcementRepository;
    AnnouncementRecipientRepository recipientRepository;
    AccountStudentRepository accountStudentRepository;
    ClassRepository classRepository;
    SubjectRepository subjectRepository;
    TeacherRepository teacherRepository;
    FinanceClient financeClient;
    NotificationService notificationService;
    CurrentUserProvider currentUserProvider;
    AuditService auditService;
    TransactionTemplate transaction;
    Clock clock;

    // ----- Sending (Admin and teachers) -----

    @PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
    public AnnouncementDTO create(AnnouncementRequest request) {
        User me = currentUserProvider.getCurrentUser();
        String scopeRef = Texts.trimToNull(request.scopeRef());
        checkScope(me, request.scope(), scopeRef, request.audience());
        Instant now = clock.instant();
        boolean later = request.scheduledAt() != null && request.scheduledAt().isAfter(now);
        // Asked before the transaction, so that no database connection waits for the other service.
        List<String> owing = later ? List.of() : studentsOwing(request.scope());
        return transaction.execute(tx -> create(request, me, scopeRef, now, later, owing));
    }

    private AnnouncementDTO create(AnnouncementRequest request, User me, String scopeRef, Instant now, boolean later,
                                   List<String> owing) {
        Announcement a = announcementRepository.save(Announcement.builder()
                .title(request.title().trim())
                .content(request.content().trim())
                .attachment(Texts.trimToNull(request.attachment()))
                .scope(request.scope())
                .scopeRef(request.scope() == AnnouncementScope.CLASS || request.scope() == AnnouncementScope.SUBJECT
                        ? scopeRef : null)
                .audience(request.scope() == AnnouncementScope.ALL ? request.audience() : null)
                .requireAck(request.requireAck())
                .scheduledAt(later ? request.scheduledAt() : null)
                .status(AnnouncementStatus.SCHEDULED)
                .sender(me)
                .createdAt(now)
                .build());
        auditService.record(AuditAction.CREATE, AuditService.ANNOUNCEMENTS_TABLE, a.getId(), null,
                AnnouncementSnapshot.of(a));
        if (!later) {
            send(a, owing);
        }
        return toDto(a, stats(List.of(a.getId())));
    }

    /** Withdraws a scheduled announcement before it goes out (by its sender or an Admin). */
    @PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
    @Transactional
    public AnnouncementDTO cancel(String id) {
        Announcement a = visible(id);
        if (a.getStatus() != AnnouncementStatus.SCHEDULED) {
            throw new AppException(ErrorCode.ANNOUNCEMENT_STATUS_INVALID);
        }
        AnnouncementSnapshot before = AnnouncementSnapshot.of(a);
        a.setStatus(AnnouncementStatus.CANCELLED);
        announcementRepository.save(a);
        auditService.record(AuditAction.UPDATE, AuditService.ANNOUNCEMENTS_TABLE, a.getId(), before,
                AnnouncementSnapshot.of(a));
        return toDto(a, Map.of());
    }

    /** The Admin sees every announcement; a teacher sees their own. Newest first. */
    @PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
    @Transactional(readOnly = true)
    public PageDTO<AnnouncementDTO> list(Pageable pageable) {
        User me = currentUserProvider.getCurrentUser();
        Page<Announcement> page = me.getRole() == Role.ADMIN
                ? announcementRepository.findAllNewestFirst(pageable)
                : announcementRepository.findBySender(me.getId(), pageable);
        Map<String, long[]> stats = stats(page.getContent().stream().map(Announcement::getId).toList());
        return PageDTO.of(page, a -> toDto(a, stats));
    }

    @PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
    @Transactional(readOnly = true)
    public AnnouncementDetailDTO get(String id) {
        Announcement a = visible(id);
        List<AnnouncementDetailDTO.Recipient> recipients = recipientRepository.findByAnnouncementId(id).stream()
                .map(r -> new AnnouncementDetailDTO.Recipient(r.getUser().getId(), r.getUser().getUsername(),
                        r.getUser().getFullName(), r.getUser().getRole(), r.getReadAt(), r.getAckAt()))
                .sorted(Comparator.comparing((AnnouncementDetailDTO.Recipient r) -> r.readAt() != null)
                        .thenComparing(r -> Objects.toString(r.fullName(), r.username())))
                .toList();
        return new AnnouncementDetailDTO(toDto(a, stats(List.of(id))), recipients);
    }

    /**
     * Sends every scheduled announcement whose time has come (the job, every minute). Returns how many. Each on its
     * own: one that can't go out now (finance-service is down) waits for the next minute without holding up the rest.
     */
    public int sendDue() {
        int sent = 0;
        for (Announcement due : announcementRepository.findDue(clock.instant())) {
            try {
                List<String> owing = studentsOwing(due.getScope());
                sent += transaction.execute(tx -> announcementRepository.findById(due.getId())
                        .filter(a -> a.getStatus() == AnnouncementStatus.SCHEDULED)
                        .map(a -> {
                            send(a, owing);
                            return 1;
                        }).orElse(0));
            } catch (RuntimeException e) {
                log.warn("Announcement {} could not be sent, trying again in a minute: {}", due.getId(), e.getMessage());
            }
        }
        return sent;
    }

    /** Empty unless the scope needs it. */
    private List<String> studentsOwing(AnnouncementScope scope) {
        return scope == AnnouncementScope.DEBTORS ? financeClient.studentIdsOwing() : List.of();
    }

    // ----- Receiving (everyone) -----

    @Transactional(readOnly = true)
    public PageDTO<ReceivedAnnouncementDTO> mine(Pageable pageable) {
        String userId = currentUserProvider.getCurrentUser().getId();
        return PageDTO.of(recipientRepository.findForUser(userId, pageable), this::toReceived);
    }

    @Transactional
    public ReceivedAnnouncementDTO markRead(String id) {
        AnnouncementRecipient r = myCopy(id);
        if (r.getReadAt() == null) {
            r.setReadAt(clock.instant());
            recipientRepository.save(r);
        }
        notificationService.markAnnouncementRead(r.getUser().getId(), id);
        return toReceived(r);
    }

    /** PH-09: "Xác nhận đã đọc" on an announcement that asks for it; confirming also marks it read. */
    @Transactional
    public ReceivedAnnouncementDTO acknowledge(String id) {
        AnnouncementRecipient r = myCopy(id);
        Instant now = clock.instant();
        if (r.getReadAt() == null) r.setReadAt(now);
        if (r.getAckAt() == null) r.setAckAt(now);
        recipientRepository.save(r);
        notificationService.markAnnouncementRead(r.getUser().getId(), id);
        return toReceived(r);
    }

    // ----- Rules -----

    private void checkScope(User me, AnnouncementScope scope, String scopeRef, AnnouncementAudience audience) {
        if (me.getRole() == Role.TEACHER) {
            // GV-09: only to a class the teacher teaches.
            if (scope != AnnouncementScope.CLASS || scopeRef == null
                    || !classRepository.existsByIdAndTeacherUserId(scopeRef, me.getId())) {
                throw new AppException(ErrorCode.UNAUTHORIZED);
            }
            return;
        }
        switch (scope) {
            case ALL -> {
                if (audience == null) throw new AppException(ErrorCode.ANNOUNCEMENT_SCOPE_INVALID);
            }
            case CLASS -> {
                if (scopeRef == null || !classRepository.existsById(scopeRef)) {
                    throw new AppException(ErrorCode.ANNOUNCEMENT_SCOPE_INVALID);
                }
            }
            case SUBJECT -> {
                if (scopeRef == null || !subjectRepository.existsById(scopeRef)) {
                    throw new AppException(ErrorCode.ANNOUNCEMENT_SCOPE_INVALID);
                }
            }
            case DEBTORS -> {
            }
        }
    }

    /** Who gets it, decided now; never the sender. owing: the students still owing fees, for DEBTORS. */
    List<User> recipientsOf(Announcement a, List<String> owing) {
        Map<String, User> users = new LinkedHashMap<>();
        switch (a.getScope()) {
            case ALL -> {
                if (a.getAudience() != AnnouncementAudience.TEACHERS) {
                    accountStudentRepository.findFamiliesOfCurrentStudents(ScheduleRules.CURRENT)
                            .forEach(u -> users.put(u.getId(), u));
                }
                if (a.getAudience() != AnnouncementAudience.FAMILIES) {
                    teacherRepository.findActiveTeacherUsers().forEach(u -> users.put(u.getId(), u));
                }
            }
            case CLASS -> accountStudentRepository.findFamiliesInClasses(ScheduleRules.CURRENT, List.of(a.getScopeRef()))
                    .forEach(u -> users.put(u.getId(), u));
            case SUBJECT -> {
                List<String> classIds = classRepository.findOpenBySubjectId(a.getScopeRef()).stream()
                        .map(Clazz::getId).toList();
                if (!classIds.isEmpty()) {
                    accountStudentRepository.findFamiliesInClasses(ScheduleRules.CURRENT, classIds)
                            .forEach(u -> users.put(u.getId(), u));
                }
            }
            case DEBTORS -> {
                if (!owing.isEmpty()) {
                    accountStudentRepository.findFamiliesOfStudents(owing).forEach(u -> users.put(u.getId(), u));
                }
            }
        }
        users.remove(a.getSender().getId());
        return new ArrayList<>(users.values());
    }

    private void send(Announcement a, List<String> owing) {
        List<User> recipients = recipientsOf(a, owing);
        AnnouncementSnapshot before = AnnouncementSnapshot.of(a);
        String preview = a.getContent().length() > 200 ? a.getContent().substring(0, 200) + "…" : a.getContent();
        for (User user : recipients) {
            recipientRepository.save(AnnouncementRecipient.builder().announcement(a).user(user).build());
            notificationService.notifyAnnouncement(user, a.getId(), a.getTitle(), preview);
        }
        a.setStatus(AnnouncementStatus.SENT);
        a.setSentAt(clock.instant());
        a.setRecipientCount(recipients.size());
        announcementRepository.save(a);
        auditService.record(AuditAction.UPDATE, AuditService.ANNOUNCEMENTS_TABLE, a.getId(), before,
                AnnouncementSnapshot.of(a));
        log.info("Announcement {} sent to {} accounts", a.getId(), recipients.size());
    }

    /** The Admin sees every announcement, a teacher only their own; anything else answers like a missing one. */
    private Announcement visible(String id) {
        User me = currentUserProvider.getCurrentUser();
        Announcement a = announcementRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.ANNOUNCEMENT_NOT_FOUND));
        if (me.getRole() != Role.ADMIN && !a.getSender().getId().equals(me.getId())) {
            throw new AppException(ErrorCode.ANNOUNCEMENT_NOT_FOUND);
        }
        return a;
    }

    private AnnouncementRecipient myCopy(String announcementId) {
        return recipientRepository.findByAnnouncementIdAndUserId(announcementId,
                        currentUserProvider.getCurrentUser().getId())
                .orElseThrow(() -> new AppException(ErrorCode.ANNOUNCEMENT_NOT_FOUND));
    }

    /** id → {recipients, read, acknowledged}. */
    private Map<String, long[]> stats(List<String> ids) {
        Map<String, long[]> out = new HashMap<>();
        if (ids.isEmpty()) return out;
        for (Object[] row : recipientRepository.stats(ids)) {
            out.put((String) row[0], new long[]{((Number) row[1]).longValue(), ((Number) row[2]).longValue(),
                    ((Number) row[3]).longValue()});
        }
        return out;
    }

    private String scopeName(Announcement a) {
        return switch (a.getScope()) {
            case ALL -> switch (a.getAudience() == null ? AnnouncementAudience.BOTH : a.getAudience()) {
                case FAMILIES -> "Toàn trung tâm: gia đình";
                case TEACHERS -> "Toàn trung tâm: giáo viên";
                case BOTH -> "Toàn trung tâm: gia đình và giáo viên";
            };
            case CLASS -> "Lớp " + classRepository.findById(a.getScopeRef()).map(Clazz::getName).orElse("?");
            case SUBJECT -> "Môn " + subjectRepository.findById(a.getScopeRef())
                    .map(com.devteria.identity_service.entity.Subject::getName).orElse("?");
            case DEBTORS -> "Gia đình còn nợ học phí";
        };
    }

    private AnnouncementDTO toDto(Announcement a, Map<String, long[]> stats) {
        long[] s = stats.getOrDefault(a.getId(), new long[3]);
        return new AnnouncementDTO(a.getId(), a.getTitle(), a.getContent(), a.getAttachment(), a.getScope(),
                a.getScopeRef(), scopeName(a), a.getAudience(), a.isRequireAck(), a.getScheduledAt(), a.getSentAt(),
                a.getStatus(), displayName(a.getSender()), a.getCreatedAt(), s[0], s[1], s[2]);
    }

    private ReceivedAnnouncementDTO toReceived(AnnouncementRecipient r) {
        Announcement a = r.getAnnouncement();
        return new ReceivedAnnouncementDTO(a.getId(), a.getTitle(), a.getContent(), a.getAttachment(),
                displayName(a.getSender()), scopeName(a), a.isRequireAck(), a.getSentAt(), r.getReadAt(),
                r.getAckAt());
    }

    static String displayName(User user) {
        if (user.getRole() == Role.ADMIN) return "Trung tâm";
        return user.getFullName() != null ? user.getFullName() : user.getUsername();
    }
}
