package com.devteria.report_service.dto;

import java.util.Collection;
import java.util.function.Predicate;

import com.devteria.report_service.source.SourceData.AttendanceRow;
import com.devteria.report_service.source.SourceData.AttendanceStatus;

/** Totals of attendance marks. rate = (present + late) / all, in percent with one decimal; null when there are none. */
public record AttendanceCounts(long present, long late, long absentNotified, long absentUnnotified, long total,
                               Double rate) {
    public static AttendanceCounts of(Collection<AttendanceRow> rows) {
        long present = sum(rows, s -> s == AttendanceStatus.PRESENT);
        long late = sum(rows, s -> s == AttendanceStatus.LATE);
        long total = sum(rows, s -> true);
        Double rate = total == 0 ? null : Math.round((present + late) * 1000.0 / total) / 10.0;
        return new AttendanceCounts(present, late, sum(rows, s -> s == AttendanceStatus.ABSENT_NOTIFIED),
                sum(rows, s -> s == AttendanceStatus.ABSENT_UNNOTIFIED), total, rate);
    }

    private static long sum(Collection<AttendanceRow> rows, Predicate<AttendanceStatus> which) {
        return rows.stream().filter(r -> which.test(r.status())).mapToLong(AttendanceRow::count).sum();
    }
}
