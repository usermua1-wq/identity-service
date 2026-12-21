package com.devteria.identity_service.service;

import com.devteria.identity_service.entity.ClassSchedule;
import com.devteria.identity_service.exception.AppException;
import com.devteria.identity_service.exception.ErrorCode;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Time clashes between weekly schedules (BR-03, BR-04). Two classes clash when, on a day both are open,
 * they meet on the same weekday at overlapping times. Weekdays use the Vietnamese numbering: 2 = Monday ... 8 = Sunday.
 */
public final class Schedules {
    public static final int MONDAY = 2;
    public static final int SUNDAY = 8;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private Schedules() {
    }

    /** One weekly slot. Times are half-open: a class ending at 19:30 doesn't clash with one starting at 19:30. */
    public record Slot(int weekday, LocalTime start, LocalTime end) {
        public static Slot of(ClassSchedule schedule) {
            return new Slot(schedule.getWeekday(), schedule.getStartTime(), schedule.getEndTime());
        }

        public boolean overlapsTime(LocalTime otherStart, LocalTime otherEnd) {
            return start.isBefore(otherEnd) && otherStart.isBefore(end);
        }

        boolean overlaps(Slot other) {
            return weekday == other.weekday && start.isBefore(other.end) && other.start.isBefore(end);
        }

        /** E.g. "T2 18:00–19:30" or "CN 08:00–09:30". */
        public String label() {
            return weekdayLabel(weekday) + " " + start + "–" + end;
        }
    }

    /** A clash: the slot of the first schedule that meets the other at the same time. */
    public record Clash(Slot slot, Slot otherSlot) {
    }

    public static List<Slot> slots(Collection<ClassSchedule> schedules) {
        return schedules.stream().map(Slot::of).toList();
    }

    /**
     * Rejects an empty schedule, a weekday outside 2..8, an end time not after the start time,
     * and two slots of the same class that overlap.
     */
    public static void validate(List<Slot> slots) {
        if (slots == null || slots.isEmpty()) {
            throw new AppException(ErrorCode.SCHEDULE_INVALID, "A class needs at least one weekly slot");
        }
        for (int i = 0; i < slots.size(); i++) {
            Slot slot = slots.get(i);
            if (slot.weekday() < MONDAY || slot.weekday() > SUNDAY) {
                throw new AppException(ErrorCode.SCHEDULE_INVALID, "Weekday must be 2 (Monday) to 8 (Sunday)");
            }
            if (slot.start() == null || slot.end() == null || !slot.end().isAfter(slot.start())) {
                throw new AppException(ErrorCode.SCHEDULE_INVALID, "A slot must end after it starts");
            }
            for (int j = 0; j < i; j++) {
                if (slot.overlaps(slots.get(j))) {
                    throw new AppException(ErrorCode.SCHEDULE_INVALID, "Two slots of the class overlap");
                }
            }
        }
    }

    /**
     * The first clash between schedule a (open from aFrom to aTo) and schedule b (open from bFrom to bTo),
     * counting only weekdays that fall inside both date ranges.
     */
    public static Optional<Clash> findClash(LocalDate aFrom, LocalDate aTo, List<Slot> a,
                                            LocalDate bFrom, LocalDate bTo, List<Slot> b) {
        LocalDate from = aFrom.isAfter(bFrom) ? aFrom : bFrom;
        LocalDate to = aTo.isBefore(bTo) ? aTo : bTo;
        if (from.isAfter(to)) {
            return Optional.empty();
        }
        for (Slot slot : a) {
            if (!occursBetween(slot.weekday(), from, to)) {
                continue;
            }
            for (Slot other : b) {
                if (slot.overlaps(other)) {
                    return Optional.of(new Clash(slot, other));
                }
            }
        }
        return Optional.empty();
    }

    static boolean occursBetween(int weekday, LocalDate from, LocalDate to) {
        if (ChronoUnit.DAYS.between(from, to) >= 6) {
            return true;
        }
        DayOfWeek day = toDayOfWeek(weekday);
        for (LocalDate date = from; !date.isAfter(to); date = date.plusDays(1)) {
            if (date.getDayOfWeek() == day) {
                return true;
            }
        }
        return false;
    }

    public static DayOfWeek toDayOfWeek(int weekday) {
        return DayOfWeek.of(weekday - 1);
    }

    public static String weekdayLabel(int weekday) {
        return weekday == SUNDAY ? "CN" : "T" + weekday;
    }

    public static String formatDate(LocalDate date) {
        return date.format(DATE);
    }
}
