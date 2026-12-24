package com.devteria.identity_service.service;

import com.devteria.identity_service.dto.internal.BillingData;
import com.devteria.identity_service.entity.*;
import com.devteria.identity_service.enums.Role;
import com.devteria.identity_service.enums.SettingKey;
import com.devteria.identity_service.repository.*;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;
import java.util.stream.Collectors;

/** What finance-service needs to make invoices: names, settings, and who had which sessions. The fee rules are there. */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@PreAuthorize("hasRole('SERVICE')")
public class BillingDataService {
    StudentRepository studentRepository;
    ClassRepository classRepository;
    UserRepository userRepository;
    EnrollmentRepository enrollmentRepository;
    EnrollmentHoldRepository enrollmentHoldRepository;
    SessionRepository sessionRepository;
    SessionGenerator sessionGenerator;
    SettingsService settingsService;

    @Transactional(readOnly = true)
    public BillingData.Directory directory() {
        return new BillingData.Directory(studentRepository.findForBilling(), classRepository.findNames(),
                userRepository.findByRole(Role.ADMIN).stream()
                        .map(u -> new BillingData.Named(u.getId(),
                                u.getFullName() != null ? u.getFullName() : u.getUsername()))
                        .toList());
    }

    @Transactional(readOnly = true)
    public BillingData.Settings settings() {
        return new BillingData.Settings(settingsService.get(SettingKey.INVOICE_DAY),
                settingsService.get(SettingKey.INVOICE_DUE_DAYS), settingsService.get(SettingKey.FEE_REMINDER_DAYS));
    }

    /** The month and the one before it, which finance-service settles on this month's invoice. */
    @Transactional
    public BillingData.BillingMonth prepare(YearMonth month) {
        // The whole month's sessions must exist before they are counted.
        sessionGenerator.generate(month.atDay(1), month.atEndOfMonth(), null);
        sessionRepository.flush();

        LocalDate from = month.minusMonths(1).atDay(1);
        LocalDate to = month.atEndOfMonth();
        List<Enrollment> enrollments = enrollmentRepository.findBillable(from, to);
        if (enrollments.isEmpty()) {
            return new BillingData.BillingMonth(List.of(), List.of());
        }
        Map<String, List<BillingData.Hold>> holds = enrollmentHoldRepository
                .findByEnrollmentIdIn(enrollments.stream().map(Enrollment::getId).toList()).stream()
                .collect(Collectors.groupingBy(h -> h.getEnrollment().getId(),
                        Collectors.mapping(h -> new BillingData.Hold(h.getFromDate(), h.getToDate()), Collectors.toList())));
        Map<String, Clazz> classes = new LinkedHashMap<>();
        enrollments.forEach(e -> classes.put(e.getClazz().getId(), e.getClazz()));
        Map<String, List<Session>> sessions = sessionRepository
                .findByClazzIdInAndDateBetweenOrderByDateAscStartTimeAsc(classes.keySet(), from, to).stream()
                .collect(Collectors.groupingBy(s -> s.getClazz().getId()));
        return new BillingData.BillingMonth(
                enrollments.stream()
                        .sorted(Comparator.comparing((Enrollment e) -> e.getStudent().getCode())
                                .thenComparing(e -> e.getClazz().getName()))
                        .map(e -> new BillingData.Enrollment(e.getId(), e.getStudent().getId(), e.getClazz().getId(),
                                e.getStatus(), e.getJoinedAt(), e.getLeftAt(), e.getHeldAt(), e.getBillableFrom(),
                                e.getDiscountPercent(), holds.getOrDefault(e.getId(), List.of())))
                        .toList(),
                classes.values().stream()
                        .map(c -> new BillingData.BillingClass(c.getId(), c.getName(),
                                c.getSchedules().stream().map(ClassSchedule::getWeekday).toList(),
                                sessions.getOrDefault(c.getId(), List.of()).stream()
                                        .map(s -> new BillingData.Session(s.getDate(), s.getStartTime(), s.getType(),
                                                s.getStatus(), s.isWholeClass()))
                                        .toList()))
                        .toList());
    }
}
