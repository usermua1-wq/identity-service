package com.devteria.identity_service.service;

import com.devteria.identity_service.dto.response.*;
import com.devteria.identity_service.exception.AppException;
import com.devteria.identity_service.exception.ErrorCode;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * AD-12 "xuất Excel": each report as an .xlsx built from the same service calls as the screen, so the file matches
 * what the Admin sees. Admin only (teachers only see their own class stats).
 */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@PreAuthorize("hasRole('ADMIN')")
public class ExcelExportService {
    static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    ReportService reportService;
    InvoiceService invoiceService;

    public record ExcelFile(String fileName, byte[] content) {
    }

    /**
     * type: classes, students, attendance, revenue, debts, teaching. month ("yyyy-MM") for students, revenue,
     * teaching and (optional) debts; from/to for attendance; classId optional for attendance and debts.
     */
    public ExcelFile export(String type, YearMonth month, LocalDate from, LocalDate to, String classId) {
        Book book = new Book();
        String name;
        switch (type) {
            case "classes" -> {
                name = "si-so-lop";
                ClassOccupancyReportDTO r = reportService.classes();
                Sheet s = book.sheet("Sĩ số lớp", "Lớp", "Môn", "Giáo viên", "Trạng thái", "Sĩ số tối đa", "Học thử",
                        "Đang học", "Bảo lưu", "Đang chiếm chỗ", "Còn trống");
                for (var row : r.classes()) {
                    book.row(s, row.className(), row.subjectName(), row.teacherName(), classStatus(row.status()),
                            row.maxStudents(), row.trial(), row.active(), row.onHold(), row.seated(), row.free());
                }
                book.row(s, "Tổng", null, null, null, r.capacity(), null, null, null, r.seated(),
                        Math.max(0, r.capacity() - r.seated()));
            }
            case "students" -> {
                YearMonth m = required(month);
                name = "hoc-sinh-moi-nghi-" + m;
                StudentFlowReportDTO r = reportService.studentFlow(m);
                Sheet s1 = book.sheet("Học sinh mới", "Mã HS", "Họ tên", "Ngày vào", "Lớp");
                r.newStudents().forEach(x -> book.row(s1, x.studentCode(), x.studentName(), x.date(), x.classes()));
                Sheet s2 = book.sheet("Học sinh nghỉ", "Mã HS", "Họ tên", "Ngày nghỉ", "Lớp");
                r.leftStudents().forEach(x -> book.row(s2, x.studentCode(), x.studentName(), x.date(), x.classes()));
            }
            case "attendance" -> {
                if (from == null || to == null) throw new AppException(ErrorCode.INVALID_KEY);
                name = "chuyen-can-" + from + "-" + to;
                AttendanceReportDTO r = reportService.attendance(from, to, classId);
                String[] head = {"", "Có mặt", "Muộn", "Vắng có báo", "Vắng không báo", "Tổng lượt", "Tỉ lệ đi học (%)"};
                Sheet s1 = book.sheet("Theo lớp", with("Lớp", head));
                r.classes().forEach(x -> attendanceRow(book, s1, x.name(), x.counts()));
                Sheet s2 = book.sheet("Theo học sinh", with("Học sinh", head));
                r.students().forEach(x -> attendanceRow(book, s2, x.detail() + " " + x.name(), x.counts()));
            }
            case "revenue" -> {
                YearMonth m = required(month);
                name = "doanh-thu-" + m;
                RevenueReportDTO r = invoiceService.revenue(m);
                Sheet s = book.sheet("Doanh thu", "Mục", "Số tiền (đ)");
                book.row(s, "Học phí tháng " + m.getMonthValue() + "/" + m.getYear(), r.billed());
                book.row(s, "Đã thu trong tháng", r.collected());
                book.row(s, "Còn nợ hiện tại", r.outstanding());
                Sheet c = book.sheet("Theo lớp", "Lớp", "Học phí (đ)");
                r.classes().forEach(x -> book.row(c, x.className(), x.billed()));
            }
            case "debts" -> {
                name = "cong-no" + (month != null ? "-" + month : "");
                DebtReportDTO r = invoiceService.debts(month != null ? month.toString() : null, classId);
                Sheet s = book.sheet("Công nợ", "Mã phiếu", "Mã HS", "Học sinh", "Tháng", "Phải đóng (đ)",
                        "Đã đóng (đ)", "Còn nợ (đ)", "Hạn đóng", "Trạng thái");
                r.items().forEach(i -> book.row(s, i.code(), i.studentCode(), i.studentName(), i.period(), i.amountDue(),
                        i.paidAmount(), i.remaining(), i.dueDate(), String.valueOf(i.status())));
                book.row(s, "Tổng", null, r.count() + " phiếu", null, null, null, r.total(), null, null);
            }
            case "teaching" -> {
                YearMonth m = required(month);
                name = "so-buoi-day-" + m;
                TeachingReportDTO r = reportService.teaching(m);
                Sheet s = book.sheet("Số buổi dạy", "Giáo viên", "Số buổi đã dạy");
                r.teachers().forEach(x -> book.row(s, x.fullName(), x.doneSessions()));
            }
            default -> throw new AppException(ErrorCode.REPORT_TYPE_INVALID);
        }
        return new ExcelFile(name + ".xlsx", book.bytes());
    }

    private static void attendanceRow(Book book, Sheet sheet, String label, AttendanceCounts c) {
        book.row(sheet, label, c.present(), c.late(), c.absentNotified(), c.absentUnnotified(), c.total(), c.rate());
    }

    private static String[] with(String first, String[] head) {
        String[] out = head.clone();
        out[0] = first;
        return out;
    }

    private static YearMonth required(YearMonth month) {
        if (month == null) throw new AppException(ErrorCode.INVALID_KEY);
        return month;
    }

    private static String classStatus(com.devteria.identity_service.enums.ClassStatus status) {
        return switch (status) {
            case UPCOMING -> "Sắp mở";
            case ACTIVE -> "Đang học";
            case CLOSED -> "Đã đóng";
        };
    }

    /** A thin wrapper over POI: bold header, numbers as numbers (money with thousands separators), dates as dates. */
    static final class Book {
        final Workbook wb = new XSSFWorkbook();
        final CellStyle header;
        final CellStyle number;
        final CellStyle decimal;
        final CellStyle date;
        final List<Sheet> sheets = new ArrayList<>();

        Book() {
            Font bold = wb.createFont();
            bold.setBold(true);
            header = wb.createCellStyle();
            header.setFont(bold);
            DataFormat format = wb.createDataFormat();
            number = wb.createCellStyle();
            number.setDataFormat(format.getFormat("#,##0"));
            decimal = wb.createCellStyle();
            decimal.setDataFormat(format.getFormat("0.0"));
            date = wb.createCellStyle();
            date.setDataFormat(format.getFormat("dd/mm/yyyy"));
        }

        Sheet sheet(String title, String... headers) {
            Sheet s = wb.createSheet(title);
            Row row = s.createRow(0);
            for (int i = 0; i < headers.length; i++) {
                Cell cell = row.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(header);
            }
            s.createFreezePane(0, 1);
            sheets.add(s);
            return s;
        }

        void row(Sheet s, Object... values) {
            Row row = s.createRow(s.getLastRowNum() + 1);
            for (int i = 0; i < values.length; i++) {
                Object v = values[i];
                if (v == null) continue;
                Cell cell = row.createCell(i);
                if (v instanceof Double d) {
                    cell.setCellValue(d);
                    cell.setCellStyle(decimal);
                } else if (v instanceof Number n) {
                    cell.setCellValue(n.doubleValue());
                    cell.setCellStyle(number);
                } else if (v instanceof LocalDate d) {
                    cell.setCellValue(d);
                    cell.setCellStyle(date);
                } else {
                    cell.setCellValue(v.toString());
                }
            }
        }

        byte[] bytes() {
            try (wb; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                for (Sheet s : sheets) {
                    int columns = s.getRow(0).getLastCellNum();
                    for (int i = 0; i < columns; i++) {
                        s.setColumnWidth(i, Math.min(60, Math.max(12, widest(s, i) + 2)) * 256);
                    }
                }
                wb.write(out);
                return out.toByteArray();
            } catch (IOException e) {
                throw new IllegalStateException("Excel export failed", e);
            }
        }

        private static int widest(Sheet s, int column) {
            int max = 0;
            for (Row row : s) {
                Cell cell = row.getCell(column);
                if (cell != null) max = Math.max(max, cell.toString().length());
            }
            return max;
        }
    }
}
