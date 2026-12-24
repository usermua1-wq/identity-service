package com.devteria.finance_service.service;

import com.devteria.finance_service.entity.FeePlan;
import com.devteria.finance_service.enums.FeeType;
import com.devteria.finance_service.identity.IdentityData.Enrollment;
import com.devteria.finance_service.identity.IdentityData.EnrollmentStatus;
import com.devteria.finance_service.identity.IdentityData.Hold;
import com.devteria.finance_service.identity.IdentityData.Session;
import com.devteria.finance_service.identity.IdentityData.SessionStatus;
import com.devteria.finance_service.identity.IdentityData.SessionType;
import com.devteria.finance_service.service.FeeCalculator.Charge;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Which sessions of a month an enrollment pays for, and how much (no database access, so it is easy to test).
 * <ul>
 *   <li>BR-10: a session the center cancelled is not charged; a makeup for the whole class is, so a cancelled
 *       session made up once counts once. A session the student missed is still charged.</li>
 *   <li>BR-11: only from the day fees start (the join day, or the day a trial became ACTIVE).</li>
 *   <li>BR-12: not during a hold, and not from the day the student left.</li>
 * </ul>
 */
public final class Billing {
    private Billing() {
    }

    /** The plan and the charge; plan is empty when the class has no fee plan for that month. */
    public record Result(Optional<FeePlan> plan, Charge charge) {
    }

    public static Result charge(Enrollment e, YearMonth month, List<Integer> weekdays, List<Session> classSessions,
                                List<FeePlan> plans, long unit) {
        List<Hold> allHolds = new ArrayList<>(e.holds());
        // Holds started before phase 4 only have Enrollment.heldAt.
        if (e.status() == EnrollmentStatus.ON_HOLD && e.heldAt() != null
                && e.holds().stream().noneMatch(h -> h.toDate() == null)) {
            allHolds.add(new Hold(e.heldAt(), null));
        }
        List<Session> billable = classSessions.stream()
                .filter(s -> YearMonth.from(s.date()).equals(month))
                .filter(Billing::chargeable)
                .filter(s -> isBillableOn(e, allHolds, s.date()))
                .sorted(Comparator.comparing(Session::date).thenComparing(Session::startTime))
                .toList();
        Optional<FeePlan> monthPlan = planForMonth(plans, month);
        if (monthPlan.isEmpty()) {
            return new Result(Optional.empty(), Charge.none());
        }
        FeePlan plan = monthPlan.get();
        if (plan.getType() == FeeType.MONTHLY) {
            int planned = plannedSessions(weekdays, month);
            return new Result(monthPlan, FeeCalculator.monthly(plan.getUnitPrice(), billable.size(), planned,
                    e.discountPercent(), unit));
        }
        List<Long> prices = billable.stream()
                .map(s -> planOn(plans, s.date()).orElse(plan).getUnitPrice())
                .toList();
        return new Result(monthPlan, FeeCalculator.perSession(prices, e.discountPercent(), unit));
    }

    /** A session that is charged to the class: not cancelled, and regular or a makeup for the whole class. */
    static boolean chargeable(Session s) {
        return s.status() != SessionStatus.CANCELLED
                && (s.type() == SessionType.REGULAR || s.wholeClass());
    }

    static boolean isBillableOn(Enrollment e, List<Hold> holds, LocalDate date) {
        if (e.billableFrom() == null || date.isBefore(e.billableFrom()) || date.isBefore(e.joinedAt())) {
            return false;
        }
        if (e.leftAt() != null && !date.isBefore(e.leftAt())) {
            return false;
        }
        return holds.stream().noneMatch(h -> h.covers(date));
    }

    /** Sessions the month has by the weekly schedule, whether or not the class runs all month. */
    static int plannedSessions(List<Integer> weekdays, YearMonth month) {
        int count = 0;
        for (LocalDate d = month.atDay(1); !d.isAfter(month.atEndOfMonth()); d = d.plusDays(1)) {
            int weekday = d.getDayOfWeek().getValue() + 1;
            count += (int) weekdays.stream().filter(w -> w == weekday).count();
        }
        return count;
    }

    /** The plan in effect on the 1st of the month, or else the first one starting during the month. */
    static Optional<FeePlan> planForMonth(List<FeePlan> plans, YearMonth month) {
        return planOn(plans, month.atDay(1)).or(() -> plans.stream()
                .filter(p -> YearMonth.from(p.getEffectiveFrom()).equals(month))
                .min(Comparator.comparing(FeePlan::getEffectiveFrom)));
    }

    static Optional<FeePlan> planOn(List<FeePlan> plans, LocalDate date) {
        return plans.stream()
                .filter(p -> !p.getEffectiveFrom().isAfter(date))
                .max(Comparator.comparing(FeePlan::getEffectiveFrom));
    }
}
