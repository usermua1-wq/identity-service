package com.devteria.finance_service.service;

import com.devteria.finance_service.configuration.AppFeeProperties;
import com.devteria.finance_service.dto.response.InvoiceGenerationDTO;
import com.devteria.finance_service.entity.FeePlan;
import com.devteria.finance_service.entity.Invoice;
import com.devteria.finance_service.entity.InvoiceLine;
import com.devteria.finance_service.entity.SystemLock;
import com.devteria.finance_service.enums.InvoiceLineKind;
import com.devteria.finance_service.enums.InvoiceStatus;
import com.devteria.finance_service.identity.IdentityClient;
import com.devteria.finance_service.identity.IdentityData.BillingClass;
import com.devteria.finance_service.identity.IdentityData.BillingMonth;
import com.devteria.finance_service.identity.IdentityData.Enrollment;
import com.devteria.finance_service.outbox.Outbox;
import com.devteria.finance_service.repository.FeePlanRepository;
import com.devteria.finance_service.repository.InvoiceLineRepository;
import com.devteria.finance_service.repository.InvoiceRepository;
import com.devteria.finance_service.service.FeeCalculator.Charge;
import com.devteria.finance_service.service.Snapshots.InvoiceSnapshot;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.YearMonth;
import java.util.*;
import java.util.stream.Collectors;

/**
 * AD-10: makes the month's DRAFT invoices, one per student with every class as a line. Fees are paid ahead
 * (decided 2026-12-12): the invoice for month M charges M's scheduled sessions; on the next month's invoice,
 * M is worked out again from what really happened (cancelled sessions, joins, holds, leaves) and the
 * difference becomes an ADJUSTMENT line. Classes, enrollments and sessions come from the identity service, read
 * before the transaction starts. The monthly job calls it; the Admin goes through InvoiceService.
 */
@Component
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class InvoiceGenerator {
    InvoiceRepository invoiceRepository;
    InvoiceLineRepository invoiceLineRepository;
    FeePlanRepository feePlanRepository;
    IdentityClient identity;
    Outbox outbox;
    RowLocks rowLocks;
    TransactionTemplate transaction;
    AppFeeProperties properties;

    public InvoiceGenerationDTO generate(YearMonth month) {
        BillingMonth data = identity.prepareMonth(month);
        return transaction.execute(tx -> generate(month, data));
    }

    private InvoiceGenerationDTO generate(YearMonth month, BillingMonth data) {
        // The Admin and the monthly job may start at once: the second waits, then finds the drafts already made.
        rowLocks.system(SystemLock.Name.INVOICE_RUN);

        YearMonth previous = month.minusMonths(1);
        // The previous month is settled only if it was billed at all (not on the very first run).
        boolean settlePrevious = invoiceRepository.existsByPeriod(previous.toString());
        // The data covers both months; without settling, who left before this one has nothing to do here.
        List<Enrollment> enrollments = data.enrollments().stream()
                .filter(e -> settlePrevious || e.leftAt() == null || !e.leftAt().isBefore(month.atDay(1)))
                .toList();
        Map<String, BillingClass> classes = data.classes().stream()
                .collect(Collectors.toMap(BillingClass::id, c -> c));
        Map<String, List<FeePlan>> plans = classes.isEmpty() ? Map.of()
                : feePlanRepository.findByClassIdIn(classes.keySet()).stream()
                .collect(Collectors.groupingBy(FeePlan::getClassId));
        List<String> enrollmentIds = enrollments.stream().map(Enrollment::id).toList();
        Map<String, List<InvoiceLine>> billedBefore = !settlePrevious || enrollmentIds.isEmpty() ? Map.of()
                : invoiceLineRepository.findBilled(enrollmentIds, previous.toString()).stream()
                .collect(Collectors.groupingBy(InvoiceLine::getEnrollmentId));

        Map<String, List<Enrollment>> byStudent = enrollments.stream()
                .collect(Collectors.groupingBy(Enrollment::studentId, LinkedHashMap::new, Collectors.toList()));
        Set<String> withoutPlan = new TreeSet<>();
        int created = 0, updated = 0, skipped = 0, voided = 0;

        for (var entry : byStudent.entrySet()) {
            String studentId = entry.getKey();
            Optional<Invoice> existing = invoiceRepository.findCurrent(studentId, month.toString());
            existing.ifPresent(rowLocks::refresh); // it may be issued at this very moment
            if (existing.isPresent() && existing.get().getStatus() != InvoiceStatus.DRAFT) {
                skipped++;
                continue;
            }
            Invoice draft = existing.orElse(null);
            List<InvoiceLine> lines = new ArrayList<>();
            for (Enrollment e : entry.getValue().stream()
                    .sorted(Comparator.comparing((Enrollment x) -> classes.get(x.classId()).name())).toList()) {
                BillingClass clazz = classes.get(e.classId());
                List<FeePlan> classPlans = plans.getOrDefault(e.classId(), List.of());

                Billing.Result current = Billing.charge(e, month, clazz.weekdays(), clazz.sessions(),
                        classPlans, properties.roundTo());
                if (current.plan().isEmpty()) {
                    if (hasChargeableSessions(e, month, clazz)) {
                        withoutPlan.add(clazz.name());
                    }
                } else if (current.charge().billable() > 0) {
                    lines.add(chargeLine(e, clazz, month, current));
                }

                if (settlePrevious) {
                    Billing.Result actual = Billing.charge(e, previous, clazz.weekdays(), clazz.sessions(),
                        classPlans, properties.roundTo());
                    List<InvoiceLine> billed = billedBefore.getOrDefault(e.id(), List.of()).stream()
                            .filter(l -> draft == null || l.getInvoice() != draft)
                            .toList();
                    adjustmentLine(e, clazz, previous, actual, billed).ifPresent(lines::add);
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
                    outbox.audit(Outbox.Action.VOID, Outbox.INVOICES_TABLE, draft.getId(), before,
                            InvoiceSnapshot.of(draft));
                    voided++;
                }
                continue;
            }

            InvoiceSnapshot before = draft == null ? null : InvoiceSnapshot.of(draft);
            Invoice invoice = draft != null ? draft : Invoice.builder()
                    .code(nextCode())
                    .studentId(studentId)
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
            invoice.setPreviousDebt(previousDebt(studentId, month.toString()));
            invoice.recalculate();
            invoiceRepository.saveAndFlush(invoice);
            outbox.audit(draft == null ? Outbox.Action.CREATE : Outbox.Action.UPDATE, Outbox.INVOICES_TABLE,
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

    private static boolean hasChargeableSessions(Enrollment e, YearMonth month, BillingClass clazz) {
        return clazz.sessions().stream().anyMatch(s -> YearMonth.from(s.date()).equals(month) && Billing.chargeable(s)
                && Billing.isBillableOn(e, e.holds(), s.date()));
    }

    private static InvoiceLine chargeLine(Enrollment e, BillingClass clazz, YearMonth month, Billing.Result result) {
        Charge c = result.charge();
        FeePlan plan = result.plan().orElseThrow();
        String what = switch (plan.getType()) {
            case MONTHLY -> c.billable() < c.planned()
                    ? "%d/%d buổi".formatted(c.billable(), c.planned()) : "trọn tháng";
            case PER_SESSION -> "%d buổi".formatted(c.billable());
        };
        return InvoiceLine.builder()
                .enrollmentId(e.id())
                .classId(clazz.id())
                .kind(InvoiceLineKind.CHARGE)
                .period(month.toString())
                .description("%s – tháng %s (%s)".formatted(clazz.name(), label(month), what))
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
    private static Optional<InvoiceLine> adjustmentLine(Enrollment e, BillingClass clazz, YearMonth month,
                                                        Billing.Result actual,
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
                .enrollmentId(e.id())
                .classId(clazz.id())
                .kind(InvoiceLineKind.ADJUSTMENT)
                .period(month.toString())
                .description("Điều chỉnh %s – tháng %s: đã thu %d buổi, thực tế %d buổi".formatted(
                        clazz.name(), label(month), billedSessions, c.billable()))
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
