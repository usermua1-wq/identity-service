package com.devteria.identity_service.service;

import com.devteria.identity_service.exception.AppException;
import com.devteria.identity_service.service.Schedules.Slot;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Schedules: time clashes for BR-03 and BR-04")
class SchedulesTest {
    static final LocalDate JAN_4 = LocalDate.of(2027, 1, 4); // Monday
    static final LocalDate MAY_31 = LocalDate.of(2027, 5, 31);

    static Slot slot(int weekday, String start, String end) {
        return new Slot(weekday, LocalTime.parse(start), LocalTime.parse(end));
    }

    @Test
    void overlappingTimeOnTheSameWeekdayClashes() {
        var clash = Schedules.findClash(JAN_4, MAY_31, List.of(slot(2, "18:00", "19:30")),
                JAN_4, MAY_31, List.of(slot(2, "19:00", "20:00")));
        assertThat(clash).isPresent();
        assertThat(clash.get().otherSlot().label()).isEqualTo("T2 19:00–20:00");
    }

    @Test
    void touchingTimesOrOtherWeekdaysDontClash() {
        assertThat(Schedules.findClash(JAN_4, MAY_31, List.of(slot(2, "18:00", "19:30")),
                JAN_4, MAY_31, List.of(slot(2, "19:30", "21:00")))).isEmpty();
        assertThat(Schedules.findClash(JAN_4, MAY_31, List.of(slot(2, "18:00", "19:30")),
                JAN_4, MAY_31, List.of(slot(3, "18:00", "19:30")))).isEmpty();
    }

    @Test
    void separateDateRangesDontClash() {
        assertThat(Schedules.findClash(JAN_4, MAY_31, List.of(slot(2, "18:00", "19:30")),
                MAY_31.plusDays(1), MAY_31.plusMonths(2), List.of(slot(2, "18:00", "19:30")))).isEmpty();
    }

    @Test
    void shortOverlapCountsOnlyTheWeekdaysInIt() {
        // The ranges share only Fri 7 and Sat 8 May 2027: a Monday slot can't clash, a Saturday slot can.
        LocalDate fri = LocalDate.of(2027, 5, 7);
        LocalDate sat = LocalDate.of(2027, 5, 8);
        assertThat(Schedules.findClash(JAN_4, sat, List.of(slot(2, "18:00", "19:30")),
                fri, MAY_31, List.of(slot(2, "18:00", "19:30")))).isEmpty();
        assertThat(Schedules.findClash(JAN_4, sat, List.of(slot(7, "08:00", "09:30")),
                fri, MAY_31, List.of(slot(7, "08:00", "09:30")))).isPresent();
    }

    @Test
    void sundayIsEight() {
        assertThat(Schedules.toDayOfWeek(8)).isEqualTo(java.time.DayOfWeek.SUNDAY);
        assertThat(Schedules.toDayOfWeek(2)).isEqualTo(java.time.DayOfWeek.MONDAY);
        assertThat(Schedules.weekdayLabel(8)).isEqualTo("CN");
    }

    @Test
    void invalidSchedulesAreRejected() {
        assertThatThrownBy(() -> Schedules.validate(List.of())).isInstanceOf(AppException.class);
        assertThatThrownBy(() -> Schedules.validate(List.of(slot(1, "18:00", "19:00")))).isInstanceOf(AppException.class);
        assertThatThrownBy(() -> Schedules.validate(List.of(slot(2, "19:00", "19:00")))).isInstanceOf(AppException.class);
        assertThatThrownBy(() -> Schedules.validate(List.of(slot(2, "18:00", "19:30"), slot(2, "19:00", "20:00"))))
                .isInstanceOf(AppException.class);
        Schedules.validate(List.of(slot(2, "18:00", "19:30"), slot(4, "18:00", "19:30"), slot(8, "08:00", "09:00")));
    }
}
