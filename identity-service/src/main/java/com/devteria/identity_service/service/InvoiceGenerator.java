package com.devteria.identity_service.service;

import com.devteria.identity_service.configuration.AppFeeProperties;
import com.devteria.identity_service.dto.response.InvoiceGenerationDTO;
import com.devteria.identity_service.entity.*;
import com.devteria.identity_service.enums.AuditAction;
import com.devteria.identity_service.enums.InvoiceLineKind;
import com.devteria.identity_service.enums.InvoiceStatus;
import com.devteria.identity_service.repository.*;
import com.devteria.identity_service.service.AuditSnapshots.InvoiceSnapshot;
import com.devteria.identity_service.service.FeeCalculator.Charge;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.YearMonth;
import java.util.*;
import java.util.stream.Collectors;

/**
 * AD-10: makes the month's DRAFT invoices, one per student with every class as a line. Fees are paid ahead
 * (decided 2026-12-12): the invoice for month M charges M's scheduled sessions; on the next month's invoice,
 * M is worked out again from what really happened (cancelled sessions, joins, holds, leaves) and the
 * difference becomes an ADJUSTMENT line. Not secured: the monthly job calls it; the Admin goes through
 * InvoiceService.
 */
@Component
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class InvoiceGenerator {
    InvoiceRepository invoiceRepository;
    InvoiceLineRepository invoiceLineRepository;
    EnrollmentRepository enrollmentRepository;
    EnrollmentHoldRepository enrollmentHoldRepository;
    FeePlanRepository feePlanRepository;
    SessionRepository sessionRepository;
    SessionGenerator sessionGenerator;
    AuditService auditService;
    RowLocks rowLocks;
    AppFeeProperties properties;

    @Transactional
    public InvoiceGenerationDTO generate(YearMonth month) {
        // The Admin and the monthly job may start at once: the second waits, then finds the drafts already made.
        rowLocks.system(SystemLock.Name.INVOICE_RUN);
        // The whole month's sessions must exist before they are counted.
        sessionGenerator.generate(month.atDay(1), month.atEndOfMonth(), null);
        sessionRepository.flush();

        YearMonth previous = month.minusMonths(1);
        // The previous month is settled only if it was billed at all (not on the very first run).
        boolean settlePrevious = invoiceRepository.existsByPeriod(previous.toString());
        List<Enrollment> enrollments = enrollmentRepository.findBillable(
                (settlePrevious ? previous : month).atDay(1), month.atEndOfMonth());
        Set<String> classIds = enrollments.stream().map(e -> e.getClazz().getId()).collect(Collectors.toSet());
        Map<String, List<FeePlan>> plans = classIds.isEmpty() ? Map.of()
                : feePlanRepository.findByClazzIdIn(classIds).stream()
                .collect(Collectors.groupingBy(p -> p.getClazz().getId()));
        Map<String, List<Session>> sessions = new HashMap<>();
        for (String classId : classIds) {
            sessions.put(classId, sessionRepository.findByClazzIdAndDateBetween(classId,
                    (settlePrevious ? previous : month).atDay(1), month.atEndOfMonth()));
        }
        List<String> enrollmentIds = enrollments.stream().map(Enrollment::getId).toList();
        Map<String, List<EnrollmentHold>> holds = enrollmentIds.isEmpty() ? Map.of()
                : enrollmentHoldRepository.findByEnrollmentIdIn(enrollmentIds).stream()
                .collect(Collectors.groupingBy(h -> h.getEnrollment().getId()));
        Map<String, List<InvoiceLine>> billedBefore = !settlePrevious || enrollmentIds.isEmpty() ? Map.of()
                : invoiceLineRepository.findBilled(enrollmentIds, previous.toString()).stream()
                .collect(Collectors.groupingBy(l -> l.getEnrollment().getId()));

        Map<Student, List<Enrollment>> byStudent = enrollments.stream()
                .collect(Collectors.groupingBy(Enrollment::getStudent, LinkedHashMap::new, Collectors.toList()));
        Set<String> withoutPlan = new TreeSet<>();
        int created = 0, updated = 0, skipped = 0, voided = 0;

        for (var entry : byStudent.entrySet()) {
            Student student = entry.getKey();
            Optional<Invoice> existing = invoiceRepository.findCurrent(student.getId(), month.toString());
            existing.ifPresent(rowLocks::refresh); // it may be issued at this very moment
            if (existing.isPresent() && existing.get().getStatus() != InvoiceStatus.DRAFT) {
                skipped++;
                continue;
            }
            Invoice draft = existing.orElse(null);
            List<InvoiceLine> lines = new ArrayList<>();
            for (Enrollment e : entry.getValue().stream()
                    .sorted(Comparator.comparing((Enrollment x) -> x.getClazz().getName())).toList()) {
                List<Session> classSessions = sessions.getOrDefault(e.getClazz().getId(), List.of());
                List<EnrollmentHold> enrollmentHolds = holds.getOrDefault(e.getId(), List.of());
                List<FeePlan> classPlans = plans.getOrDefault(e.getClazz().getId(), List.of());

                Billing.Result current = Billing.charge(e, month, classSessions, enrollmentHolds, classPlans,
                        properties.roundTo());
                if (current.plan().isEmpty()) {
                    if (hasChargeableSessions(e, month, classSessions, enrollmentHolds)) {
                        withoutPlan.add(e.getClazz().getName());
                    }
                } else if (current.charge().billable() > 0) {
                    lines.add(chargeLine(e, month, current));
                }

                if (settlePrevious) {
                    Billing.Result actual = Billing.charge(e, previous, classSessions, enrollmentHolds, classPlans,
                            properties.roundTo());
                    List<InvoiceLine> billed = billedBefore.getOrDefault(e.getId(), List.of()).stream()
                            .filter(l -> draft == null || l.getInvoice() != draft)
                            .toList();
                    adjustmentLine(e, previous, actual, billed).ifPresent(lines::add);
                }
            }

            List<InvoiceLine> manual = draft == null ? List.of()
                    : draft.getLines().stream().filter(l -> l.getKind() == InvoiceLineKind.MANUAL).toList();
            if (lines.isEmpty() && manual.isEmpty()) {
                if (draft != null) {
                    InvoiceSnapshot before = InvoiceSnapshot.of(draft);
                    draft.setStatus(InvoiceStatus.VOID);
                    draft.setVoidReason("Không còn khoản phải thu khi lập lại phiếu");
                    invoiceRepository.save(draft);
                    auditService.record(AuditAction.VOID, AuditService.INVOICES_TABLE, draft.getId(), before,
                            InvoiceSnapshot.of(draft));
                    voided++;
                }
                continue;
            }

            InvoiceSnapshot before = draft == null ? null : InvoiceSnapshot.of(draft);
            Invoice invoice = draft != null ? draft : Invoice.builder()
                    .code(nextCode())
                    .student(student)
                    .period(month.toString())
                    .status(InvoiceStatus.DRAFT)
                    .build();
            invoice.getLines().removeIf(l -> l.getKind() != InvoiceLineKind.MANUAL);
            int order = 0;
            for (InvoiceLine line : lines) {
                line.setInvoice(invoice);
                line.setSortOrder(order++);
                invoice.getLines().add(line);
            }
            for (InvoiceLine line : manual) {
                line.setSortOrder(order++);
            }
            invoice.setPreviousDebt(previousDebt(student.getId(), month.toString()));
            invoice.recalculate();
            invoiceRepository.saveAndFlush(invoice);
            auditService.record(draft == null ? AuditAction.CREATE : AuditAction.UPDATE, AuditService.INVOICES_TABLE,
                    invoice.getId(), before, InvoiceSnapshot.of(invoice));
            if (draft == null) {
                created++;
            } else {
                updated++;
            }
        }
        return new InvoiceGenerationDTO(month.toString(), created, updated, skipped, voided, List.copyOf(withoutPlan));
    }

    /** What is left on the student's open invoice before that month (negative = credit), or 0. */
    long previousDebt(String studentId, String period) {
        return invoiceRepository.findOpenBefore(studentId, period).stream().findFirst().map(Invoice::remaining).orElse(0L);
    }

    private static boolean hasChargeableSessions(Enrollment e, YearMonth month, List<Session> sessions,
                                                 List<EnrollmentHold> holds) {
        return sessions.stream().anyMatch(s -> YearMonth.from(s.getDate()).equals(month) && Billing.chargeable(s)
                && Billing.isBillableOn(e, holds, s.getDate()));
    }

    private static InvoiceLine chargeLine(Enrollment e, YearMonth month, Billing.Result result) {
        Charge c = result.charge();
        FeePlan plan = result.plan().orElseThrow();
        String what = switch (plan.getType()) {
            case MONTHLY -> c.billable() < c.planned()
                    ? "%d/%d buổi".formatted(c.billable(), c.planned()) : "trọn tháng";
            case PER_SESSION -> "%d buổi".formatted(c.billable());
        };
        return InvoiceLine.builder()
                .enrollment(e)
                .kind(InvoiceLineKind.CHARGE)
                .period(month.toString())
                .description("%s – tháng %s (%s)".formatted(e.getClazz().getName(), label(month), what))
                .feeType(plan.getType())
                .billableSessions(c.billable())
                .plannedSessions(c.planned())
                .unitPrice(c.unitPrice())
                .discountPercent(c.discountPercent())
                .amount(c.amount())
                .discount(c.discount())
                .build();
    }

    /** The difference between what the month really costs and what its invoices already charged. */
    private static Optional<InvoiceLine> adjustmentLine(Enrollment e, YearMonth month, Billing.Result actual,
                                                        List<InvoiceLine> billed) {
        long billedAmount = billed.stream().mapToLong(InvoiceLine::getAmount).sum();
        long billedDiscount = billed.stream().mapToLong(InvoiceLine::getDiscount).sum();
        int billedSessions = billed.stream().mapToInt(InvoiceLine::getBillableSessions).sum();
        Charge c = actual.charge();
        long amount = c.amount() - billedAmount;
        long discount = c.discount() - billedDiscount;
        if (amount == 0 && discount == 0) {
            return Optional.empty();
        }
        return Optional.of(InvoiceLine.builder()
                .enrollment(e)
                .kind(InvoiceLineKind.ADJUSTMENT)
                .period(month.toString())
                .description("Điều chỉnh %s – tháng %s: đã thu %d buổi, thực tế %d buổi".formatted(
                        e.getClazz().getName(), label(month), billedSessions, c.billable()))
                .feeType(actual.plan().map(FeePlan::getType).orElse(null))
                .billableSessions(c.billable() - billedSessions)
                .plannedSessions(c.planned())
                .unitPrice(c.unitPrice())
                .discountPercent(c.discountPercent())
                .amount(amount)
                .discount(discount)
                .build());
    }

    static String label(YearMonth month) {
        return "%02d/%d".formatted(month.getMonthValue(), month.getYear());
    }

    private String nextCode() {
        String max = invoiceRepository.findMaxCode();
        int next = max == null ? 1 : Integer.parseInt(max.substring(2)) + 1;
        return "PT%05d".formatted(next);
    }
}
