package com.devteria.identity_service.service;

import com.devteria.identity_service.configuration.AppSessionProperties;
import com.devteria.identity_service.entity.ClassSchedule;
import com.devteria.identity_service.entity.Clazz;
import com.devteria.identity_service.entity.Room;
import com.devteria.identity_service.entity.Session;
import com.devteria.identity_service.entity.Teacher;
import com.devteria.identity_service.enums.SessionStatus;
import com.devteria.identity_service.enums.SessionType;
import com.devteria.identity_service.repository.AbsenceNoticeRepository;
import com.devteria.identity_service.repository.AttendanceRepository;
import com.devteria.identity_service.repository.ClassRepository;
import com.devteria.identity_service.repository.SessionRepository;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/**
 * AD-06: creates REGULAR sessions from the weekly schedules, and keeps not-yet-held sessions in step when a class
 * changes. Not secured: the nightly job and the class services call it; the Admin endpoint goes through SessionService.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class SessionGenerator {
    SessionRepository sessionRepository;
    ClassRepository classRepository;
    AttendanceRepository attendanceRepository;
    AbsenceNoticeRepository absenceNoticeRepository;
    AppSessionProperties properties;
    Clock clock;

    /**
     * Creates the missing sessions of open classes for [from, to]. Running it again creates nothing new: a session
     * remembers the slot it came from, even after being moved or cancelled.
     *
     * @return how many sessions were created
     */
    @Transactional
    public int generate(LocalDate from, LocalDate to, String classId) {
        List<Clazz> classes = classId == null ? classRepository.findAllOpen()
                : classRepository.findById(classId).filter(c -> !c.isClosed()).map(List::of).orElse(List.of());
        int created = 0;
        for (Clazz clazz : classes) {
            LocalDate first = from.isAfter(clazz.getStartDate()) ? from : clazz.getStartDate();
            LocalDate last = to.isBefore(clazz.getEndDate()) ? to : clazz.getEndDate();
            for (LocalDate date = first; !date.isAfter(last); date = date.plusDays(1)) {
                int weekday = date.getDayOfWeek().getValue() + 1;
                for (ClassSchedule slot : clazz.getSchedules()) {
                    if (slot.getWeekday() != weekday || sessionRepository
                            .existsByClazzIdAndOriginDateAndOriginStartTime(clazz.getId(), date, slot.getStartTime())) {
                        continue;
                    }
                    sessionRepository.save(Session.builder()
                            .clazz(clazz)
                            .date(date)
                            .startTime(slot.getStartTime())
                            .endTime(slot.getEndTime())
                            .room(clazz.getRoom())
                            .teacher(clazz.getTeacher())
                            .type(SessionType.REGULAR)
                            .status(SessionStatus.SCHEDULED)
                            .originDate(date)
                            .originStartTime(slot.getStartTime())
                            .build());
                    created++;
                }
            }
        }
        return created;
    }

    /** The configured weeks ahead, from today. */
    @Transactional
    public int generateAhead(String classId) {
        LocalDate today = LocalDate.now(clock);
        return generate(today, today.plusWeeks(properties.generateWeeks()).minusDays(1), classId);
    }

    /**
     * After a class's dates, schedule, teacher or room change: upcoming REGULAR sessions whose slot no longer exists
     * are removed (or cancelled when attendance or an absence notice points at them); the rest follow the new room
     * and teacher unless they have a substitute or another room on purpose. Then the missing ones are generated.
     */
    @Transactional
    public void onClassChanged(Clazz clazz, Teacher oldTeacher, Room oldRoom) {
        LocalDate today = LocalDate.now(clock);
        for (Session session : sessionRepository.findFromDate(clazz.getId(), today, SessionStatus.SCHEDULED)) {
            if (session.getType() != SessionType.REGULAR || !session.startsAt(clock.getZone()).isAfter(clock.instant())) {
                continue;
            }
            // A session belongs to the weekly slot with its origin weekday and start time.
            ClassSchedule slot = session.getOriginDate().isBefore(clazz.getStartDate())
                    || session.getOriginDate().isAfter(clazz.getEndDate()) ? null
                    : clazz.getSchedules().stream()
                    .filter(s -> s.getWeekday() == session.getOriginDate().getDayOfWeek().getValue() + 1
                            && s.getStartTime().equals(session.getOriginStartTime()))
                    .findFirst().orElse(null);
            if (slot == null) {
                if (attendanceRepository.existsBySessionId(session.getId())
                        || absenceNoticeRepository.existsBySessionId(session.getId())) {
                    session.setStatus(SessionStatus.CANCELLED);
                    session.setNote("Lịch lớp thay đổi");
                    sessionRepository.save(session);
                } else {
                    sessionRepository.delete(session);
                }
                continue;
            }
            // Only the end time can differ here; a moved session keeps the hours it was moved to.
            if (!session.isMoved()) {
                session.setEndTime(slot.getEndTime());
            }
            if (session.getTeacher().getId().equals(oldTeacher.getId())) {
                session.setTeacher(clazz.getTeacher());
            }
            if (session.getRoom().getId().equals(oldRoom.getId())) {
                session.setRoom(clazz.getRoom());
            }
            sessionRepository.save(session);
        }
        sessionRepository.flush();
        generateAhead(clazz.getId());
    }

    /** A closed class: its upcoming sessions are cancelled. */
    @Transactional
    public void cancelUpcoming(Clazz clazz) {
        for (Session session : sessionRepository.findFromDate(clazz.getId(), LocalDate.now(clock), SessionStatus.SCHEDULED)) {
            if (session.startsAt(clock.getZone()).isAfter(clock.instant())) {
                session.setStatus(SessionStatus.CANCELLED);
                session.setNote("Lớp đã đóng");
                sessionRepository.save(session);
            }
        }
    }

    /**
     * A teacher who stops working: upcoming sessions they would teach go to the class's teacher
     * (their own classes have already been handed to a replacement).
     */
    @Transactional
    public void handBackSessions(Teacher teacher) {
        for (Session session : sessionRepository.findScheduledForTeacher(teacher.getId(), LocalDate.now(clock))) {
            session.setTeacher(session.getClazz().getTeacher());
            sessionRepository.save(session);
        }
    }
}
