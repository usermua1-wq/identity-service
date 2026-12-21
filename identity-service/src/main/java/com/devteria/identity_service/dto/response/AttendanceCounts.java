package com.devteria.identity_service.dto.response;

import com.devteria.identity_service.enums.AttendanceStatus;

import java.util.Collection;

/** Totals of attendance marks. rate = (present + late) / all, in percent with one decimal; null when there are none. */
public record AttendanceCounts(long present, long late, long absentNotified, long absentUnnotified, long total,
                               Double rate) {
    public static AttendanceCounts of(Collection<AttendanceStatus> statuses) {
        long present = statuses.stream().filter(s -> s == AttendanceStatus.PRESENT).count();
        long late = statuses.stream().filter(s -> s == AttendanceStatus.LATE).count();
        long notified = statuses.stream().filter(s -> s == AttendanceStatus.ABSENT_NOTIFIED).count();
        long unnotified = statuses.stream().filter(s -> s == AttendanceStatus.ABSENT_UNNOTIFIED).count();
        long total = statuses.size();
        Double rate = total == 0 ? null : Math.round((present + late) * 1000.0 / total) / 10.0;
        return new AttendanceCounts(present, late, notified, unnotified, total, rate);
    }
}
