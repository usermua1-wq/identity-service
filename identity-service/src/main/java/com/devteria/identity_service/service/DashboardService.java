package com.devteria.identity_service.service;

import com.devteria.identity_service.dto.response.GradeStatsDTO;
import com.devteria.identity_service.enums.StudentStatus;
import com.devteria.identity_service.repository.StudentRepository;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The Admin overview page (not in the spec; added on the user's request, 2026-12-13). */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@PreAuthorize("hasRole('ADMIN')")
public class DashboardService {
    static final int FIRST_GRADE = 6;
    static final int LAST_GRADE = 12;
    private static final Pattern NUMBER = Pattern.compile("\\d+");

    StudentRepository studentRepository;

    /** Active students by school grade; the grade is the first number in the free-text field ("Lớp 9", "10A1"). */
    @Transactional(readOnly = true)
    public GradeStatsDTO studentsByGrade() {
        long[] counts = new long[LAST_GRADE + 1];
        long total = 0;
        long other = 0;
        for (Object[] row : studentRepository.countBySchoolGrade(StudentStatus.ACTIVE)) {
            long count = ((Number) row[1]).longValue();
            total += count;
            Integer grade = gradeOf((String) row[0]);
            if (grade == null) other += count;
            else counts[grade] += count;
        }
        List<GradeStatsDTO.GradeCount> grades = new ArrayList<>();
        for (int g = FIRST_GRADE; g <= LAST_GRADE; g++) grades.add(new GradeStatsDTO.GradeCount(g, counts[g]));
        return new GradeStatsDTO(total, grades, other);
    }

    public static Integer gradeOf(String schoolGrade) {
        if (schoolGrade == null) return null;
        Matcher m = NUMBER.matcher(schoolGrade);
        if (!m.find() || m.group().length() > 2) return null;
        int grade = Integer.parseInt(m.group());
        return grade >= FIRST_GRADE && grade <= LAST_GRADE ? grade : null;
    }
}
