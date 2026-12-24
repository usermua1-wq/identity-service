package com.devteria.report_service.report;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;

import com.devteria.report_service.dto.*;
import com.devteria.report_service.error.AppException;
import com.devteria.report_service.error.ErrorCode;
import com.devteria.report_service.source.SourceClient;
import com.devteria.report_service.source.SourceData.AttendanceRow;
import com.devteria.report_service.source.SourceData.EnrollmentRow;
import com.devteria.report_service.source.SourceData.EnrollmentStatus;

/** AD-12: seats, new and leaving students, attendance, sessions taught, revenue and debts. */
@Service
public class ReportService {
    private final SourceClient source;

    public ReportService(SourceClient source) {
        this.source = source;
    }

    /** Attendance rate by class and by student; for one class when classId is given. */
    public AttendanceReportDTO attendance(LocalDate from, LocalDate to, String classId) {
        if (to.isBefore(from)) {
            throw new AppException(ErrorCode.DATE_RANGE_INVALID);
        }
        List<AttendanceRow> rows = source.attendance(from, to, classId);
        return new AttendanceReportDTO(from, to,
                counted(rows, AttendanceRow::classId, AttendanceRow::className, r -> null),
                counted(rows, AttendanceRow::studentId, AttendanceRow::studentName, AttendanceRow::studentCode));
    }

    private static List<AttendanceReportDTO.Row> counted(List<AttendanceRow> rows, Function<AttendanceRow, String> id,
                                                         Function<AttendanceRow, String> name,
                                                         Function<AttendanceRow, String> detail) {
        return rows.stream().collect(Collectors.groupingBy(id, LinkedHashMap::new, Collectors.toList()))
                .entrySet().stream()
                .map(e -> new AttendanceReportDTO.Row(e.getKey(), name.apply(e.getValue().get(0)),
                        detail.apply(e.getValue().get(0)), AttendanceCounts.of(e.getValue())))
                .sorted(Comparator.comparing(AttendanceReportDTO.Row::name))
                .toList();
    }

    /** Seats per class that isn't closed, by class name. */
    public ClassOccupancyReportDTO classes() {
        List<ClassOccupancyReportDTO.Row> rows = source.classes().stream()
                .map(c -> {
                    long seated = c.trial() + c.active();
                    return new ClassOccupancyReportDTO.Row(c.classId(), c.className(), c.subjectName(),
                            c.teacherName(), c.status(), c.maxStudents(), c.trial(), c.active(), c.onHold(), seated,
                            Math.max(0, c.maxStudents() - seated));
                })
                .sorted(Comparator.comparing(ClassOccupancyReportDTO.Row::className))
                .toList();
        return new ClassOccupancyReportDTO(rows, rows.stream().mapToLong(ClassOccupancyReportDTO.Row::seated).sum(),
                rows.stream().mapToLong(ClassOccupancyReportDTO.Row::maxStudents).sum());
    }

    /** Students new to the center and students who left it, in one month. */
    public StudentFlowReportDTO studentFlow(YearMonth month) {
        Map<String, List<EnrollmentRow>> byStudent = source.enrollments().stream()
                .collect(Collectors.groupingBy(EnrollmentRow::studentId));
        List<StudentFlowReportDTO.Row> newRows = new ArrayList<>();
        List<StudentFlowReportDTO.Row> leftRows = new ArrayList<>();
        byStudent.forEach((studentId, list) -> {
            EnrollmentRow student = list.get(0);
            LocalDate first = list.stream().map(EnrollmentRow::joinedAt).min(Comparator.naturalOrder()).orElseThrow();
            if (YearMonth.from(first).equals(month)) {
                newRows.add(new StudentFlowReportDTO.Row(studentId, student.studentCode(), student.studentName(),
                        first, classNames(list.stream().filter(e -> YearMonth.from(e.joinedAt()).equals(month)))));
            }
            boolean anyOpen = list.stream().anyMatch(e -> e.status() != EnrollmentStatus.LEFT);
            LocalDate last = list.stream().map(EnrollmentRow::leftAt).filter(Objects::nonNull)
                    .max(Comparator.naturalOrder()).orElse(null);
            if (!anyOpen && last != null && YearMonth.from(last).equals(month)) {
                leftRows.add(new StudentFlowReportDTO.Row(studentId, student.studentCode(), student.studentName(),
                        last, classNames(list.stream().filter(e -> last.equals(e.leftAt())))));
            }
        });
        Comparator<StudentFlowReportDTO.Row> order = Comparator.comparing(StudentFlowReportDTO.Row::date)
                .thenComparing(StudentFlowReportDTO.Row::studentCode);
        newRows.sort(order);
        leftRows.sort(order);
        return new StudentFlowReportDTO(month.toString(), newRows, leftRows);
    }

    private static String classNames(Stream<EnrollmentRow> enrollments) {
        return enrollments.map(EnrollmentRow::className).distinct().sorted().collect(Collectors.joining(", "));
    }

    /** Sessions done in the month, counted for the teacher who taught them (the substitute, if any). */
    public TeachingReportDTO teaching(YearMonth month) {
        return new TeachingReportDTO(month.toString(), source.teaching(month).stream()
                .map(t -> new TeachingReportDTO.Row(t.teacherId(), t.fullName(), t.doneSessions()))
                .sorted(Comparator.comparing(TeachingReportDTO.Row::fullName))
                .toList());
    }

    public RevenueReportDTO revenue(YearMonth month) {
        return source.revenue(month);
    }

    public DebtReportDTO debts(YearMonth month, String classId) {
        return source.debts(month, classId);
    }
}
