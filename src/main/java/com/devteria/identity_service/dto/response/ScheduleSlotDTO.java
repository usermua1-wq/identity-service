package com.devteria.identity_service.dto.response;

import com.devteria.identity_service.entity.ClassSchedule;

import java.time.LocalTime;

/** weekday: 2 = Monday ... 8 = Sunday. */
public record ScheduleSlotDTO(int weekday, LocalTime startTime, LocalTime endTime) {
    public static ScheduleSlotDTO of(ClassSchedule s) {
        return new ScheduleSlotDTO(s.getWeekday(), s.getStartTime(), s.getEndTime());
    }
}
