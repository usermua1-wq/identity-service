package com.devteria.identity_service.service;

import com.devteria.identity_service.dto.request.ConversationRequest;
import com.devteria.identity_service.dto.request.MessageRequest;
import com.devteria.identity_service.dto.response.ContactDTO;
import com.devteria.identity_service.dto.response.ConversationDTO;
import com.devteria.identity_service.dto.response.MessageDTO;
import com.devteria.identity_service.dto.response.PageDTO;
import com.devteria.identity_service.entity.*;
import com.devteria.identity_service.enums.Role;
import com.devteria.identity_service.enums.UserStatus;
import com.devteria.identity_service.exception.AppException;
import com.devteria.identity_service.exception.ErrorCode;
import com.devteria.identity_service.repository.*;
import com.devteria.identity_service.security.CurrentUserProvider;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

/**
 * GV-10 / PH-10 messages, BR-15: a family talks with the teachers currently teaching one of its children (the class's
 * own teacher, in a class not closed) and with the Admin; the Admin talks with every family. Teachers don't message
 * each other or the Admin here. The rule is checked on every new message, so once a teacher stops teaching the child
 * the old conversation stays readable but nobody can add to it.
 */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class MessageService {
    ConversationRepository conversationRepository;
    MessageRepository messageRepository;
    UserRepository userRepository;
    AccountStudentRepository accountStudentRepository;
    EnrollmentRepository enrollmentRepository;
    TeacherRepository teacherRepository;
    ClassRepository classRepository;
    CurrentUserProvider currentUserProvider;
    Clock clock;

    @Transactional(readOnly = true)
    public List<ContactDTO> contacts() {
        User me = currentUserProvider.getCurrentUser();
        return switch (me.getRole()) {
            case FAMILY -> familyContacts(me);
            case TEACHER -> teacherContacts(me);
            case ADMIN -> userRepository.findByRoleAndStatusOrderByFullNameAscUsernameAsc(Role.FAMILY, UserStatus.ACTIVE)
                    .stream().map(u -> new ContactDTO(u.getId(), name(u), Role.FAMILY, childrenOf(u))).toList();
        };
    }

    @Transactional(readOnly = true)
    public List<ConversationDTO> conversations() {
        User me = currentUserProvider.getCurrentUser();
        List<Conversation> list = conversationRepository.findForUser(me.getId());
        Map<String, Long> unread = new HashMap<>();
        if (!list.isEmpty()) {
            for (Object[] row : messageRepository.unreadByConversation(list.stream().map(Conversation::getId).toList(),
                    me.getId())) {
                unread.put((String) row[0], ((Number) row[1]).longValue());
            }
        }
        return list.stream().map(c -> toDto(c, me, unread.getOrDefault(c.getId(), 0L))).toList();
    }

    @Transactional(readOnly = true)
    public long countUnread() {
        return messageRepository.countUnread(currentUserProvider.getCurrentUser().getId());
    }

    /** Finds or starts the conversation with this account; refused (1090) if BR-15 doesn't allow it. */
    @Transactional
    public ConversationDTO open(ConversationRequest request) {
        User me = currentUserProvider.getCurrentUser();
        User other = userRepository.findById(request.userId())
                .orElseThrow(() -> new AppException(ErrorCode.MESSAGE_NOT_ALLOWED));
        User family = me.getRole() == Role.FAMILY ? me : other;
        User staff = me.getRole() == Role.FAMILY ? other : me;
        if (!allowed(family, staff)) {
            throw new AppException(ErrorCode.MESSAGE_NOT_ALLOWED);
        }
        Conversation c = conversationRepository.findByFamilyIdAndStaffId(family.getId(), staff.getId())
                .orElseGet(() -> conversationRepository.save(Conversation.builder()
                        .family(family).staff(staff).createdAt(clock.instant()).build()));
        return toDto(c, me, 0);
    }

    /** A page of messages, newest first; opening it marks the other member's messages read. */
    @Transactional
    public PageDTO<MessageDTO> messages(String conversationId, Pageable pageable) {
        User me = currentUserProvider.getCurrentUser();
        Conversation c = mine(conversationId, me);
        messageRepository.markRead(c.getId(), me.getId(), clock.instant());
        return PageDTO.of(messageRepository.findPage(c.getId(), pageable), m -> toDto(m, me));
    }

    @Transactional
    public MessageDTO send(String conversationId, MessageRequest request) {
        User me = currentUserProvider.getCurrentUser();
        Conversation c = mine(conversationId, me);
        if (!allowed(c.getFamily(), c.getStaff())) {
            throw new AppException(ErrorCode.MESSAGE_NOT_ALLOWED);
        }
        Instant now = clock.instant();
        Message m = messageRepository.save(Message.builder()
                .conversation(c).sender(me).content(request.content().trim()).createdAt(now).build());
        c.setLastMessageAt(now);
        conversationRepository.save(c);
        return toDto(m, me);
    }

    // ----- BR-15 -----

    /** family must be a FAMILY account; staff an ADMIN, or a TEACHER teaching one of the family's children now. */
    boolean allowed(User family, User staff) {
        if (family.getRole() != Role.FAMILY || family.getStatus() != UserStatus.ACTIVE
                || staff.getStatus() != UserStatus.ACTIVE) {
            return false;
        }
        if (staff.getRole() == Role.ADMIN) return true;
        if (staff.getRole() != Role.TEACHER) return false;
        List<String> classIds = openClassIdsOf(staff);
        return !classIds.isEmpty()
                && accountStudentRepository.familyHasStudentIn(family.getId(), ScheduleRules.CURRENT, classIds);
    }

    private List<String> openClassIdsOf(User teacherUser) {
        return teacherRepository.findByUserId(teacherUser.getId())
                .map(t -> classRepository.findOpenByTeacherId(t.getId()).stream().map(Clazz::getId).toList())
                .orElse(List.of());
    }

    private List<ContactDTO> familyContacts(User me) {
        // Teacher user id → "Toán 9 (An)"-style detail.
        Map<String, User> teachers = new LinkedHashMap<>();
        Map<String, Set<String>> details = new HashMap<>();
        for (AccountStudent link : accountStudentRepository.findByUserId(me.getId())) {
            Student s = link.getStudent();
            for (Enrollment e : enrollmentRepository.findOpenByStudentId(s.getId(), ScheduleRules.CURRENT)) {
                User t = e.getClazz().getTeacher().getUser();
                if (t.getStatus() != UserStatus.ACTIVE) continue;
                teachers.putIfAbsent(t.getId(), t);
                details.computeIfAbsent(t.getId(), k -> new TreeSet<>())
                        .add(e.getClazz().getName() + " (" + s.getFullName() + ")");
            }
        }
        List<ContactDTO> out = new ArrayList<>();
        for (User admin : userRepository.findByRoleAndStatusOrderByFullNameAscUsernameAsc(Role.ADMIN, UserStatus.ACTIVE)) {
            out.add(new ContactDTO(admin.getId(), name(admin), Role.ADMIN, "Trung tâm"));
        }
        teachers.values().stream().sorted(Comparator.comparing(MessageService::name))
                .forEach(t -> out.add(new ContactDTO(t.getId(), name(t), Role.TEACHER,
                        "Giáo viên " + String.join(", ", details.get(t.getId())))));
        return out;
    }

    private List<ContactDTO> teacherContacts(User me) {
        Map<String, User> families = new LinkedHashMap<>();
        Map<String, Set<String>> details = new HashMap<>();
        Teacher teacher = teacherRepository.findByUserId(me.getId()).orElse(null);
        if (teacher == null) return List.of();
        for (Clazz clazz : classRepository.findOpenByTeacherId(teacher.getId())) {
            for (Enrollment e : enrollmentRepository.findByClassId(clazz.getId(), ScheduleRules.CURRENT)) {
                for (AccountStudent link : accountStudentRepository.findByStudentId(e.getStudent().getId())) {
                    User f = link.getUser();
                    if (f.getStatus() != UserStatus.ACTIVE) continue;
                    families.putIfAbsent(f.getId(), f);
                    details.computeIfAbsent(f.getId(), k -> new TreeSet<>())
                            .add(e.getStudent().getFullName() + " – " + clazz.getName());
                }
            }
        }
        return families.values().stream().sorted(Comparator.comparing(MessageService::name))
                .map(f -> new ContactDTO(f.getId(), name(f), Role.FAMILY,
                        "Phụ huynh " + String.join(", ", details.get(f.getId()))))
                .toList();
    }

    private String childrenOf(User family) {
        String names = accountStudentRepository.findByUserId(family.getId()).stream()
                .map(l -> l.getStudent().getFullName()).collect(Collectors.joining(", "));
        return names.isEmpty() ? null : "Phụ huynh " + names;
    }

    private Conversation mine(String id, User me) {
        Conversation c = conversationRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.CONVERSATION_NOT_FOUND));
        if (!c.hasMember(me.getId())) {
            throw new AppException(ErrorCode.CONVERSATION_NOT_FOUND);
        }
        return c;
    }

    private ConversationDTO toDto(Conversation c, User me, long unread) {
        User other = c.other(me.getId());
        String detail = other.getRole() == Role.FAMILY ? childrenOf(other)
                : other.getRole() == Role.ADMIN ? "Trung tâm" : "Giáo viên";
        String last = messageRepository.findFirstByConversationIdOrderByIdDesc(c.getId())
                .map(Message::getContent).orElse(null);
        return new ConversationDTO(c.getId(), other.getId(), name(other), other.getRole(), detail, last,
                c.getLastMessageAt(), unread, allowed(c.getFamily(), c.getStaff()));
    }

    private static MessageDTO toDto(Message m, User me) {
        return new MessageDTO(m.getId(), m.getSender().getId(), m.getSender().getId().equals(me.getId()),
                m.getContent(), m.getCreatedAt(), m.getReadAt());
    }

    static String name(User u) {
        if (u.getRole() == Role.ADMIN && u.getFullName() == null) return "Trung tâm (" + u.getUsername() + ")";
        return u.getFullName() != null ? u.getFullName() : u.getUsername();
    }
}
