package com.devteria.identity_service.service;

import java.util.List;

/**
 * The fee formula in whole đồng, no floating point:
 * Phải thu = Σ (buổi tính phí × đơn giá) − giảm giá + nợ kỳ trước.
 * Every amount is rounded half up to the rounding unit (1.000 đ by default).
 */
public final class FeeCalculator {
    private FeeCalculator() {
    }

    /** The charge of one enrollment for one month. billable: sessions charged; planned: sessions of the month (MONTHLY). */
    public record Charge(int billable, int planned, long unitPrice, int discountPercent, long amount, long discount) {
        public long net() {
            return amount - discount;
        }

        public static Charge none() {
            return new Charge(0, 0, 0, 0, 0, 0);
        }
    }

    /**
     * MONTHLY: the month's price for the sessions charged out of those the month has by the schedule. Joining
     * mid-month (BR-11) and cancelled sessions without a makeup (BR-10) both lower billable. Never more than the
     * monthly price.
     */
    public static Charge monthly(long monthlyPrice, int billable, int planned, int discountPercent, long unit) {
        if (planned <= 0 || billable <= 0) {
            return new Charge(Math.max(billable, 0), Math.max(planned, 0), monthlyPrice, discountPercent, 0, 0);
        }
        int charged = Math.min(billable, planned);
        long amount = roundDiv(monthlyPrice * charged, (long) planned * unit) * unit;
        return new Charge(charged, planned, monthlyPrice, discountPercent, amount, discountOf(amount, discountPercent, unit));
    }

    /** PER_SESSION: the sum of each charged session's price (a price change mid-month applies from its date). */
    public static Charge perSession(List<Long> sessionPrices, int discountPercent, long unit) {
        long sum = sessionPrices.stream().mapToLong(Long::longValue).sum();
        long amount = round(sum, unit);
        long unitPrice = sessionPrices.isEmpty() ? 0 : sessionPrices.get(sessionPrices.size() - 1);
        return new Charge(sessionPrices.size(), 0, unitPrice, discountPercent, amount,
                discountOf(amount, discountPercent, unit));
    }

    /** The discount on an amount, rounded to the unit. */
    public static long discountOf(long amount, int discountPercent, long unit) {
        if (discountPercent <= 0) {
            return 0;
        }
        return roundDiv(amount * Math.min(discountPercent, 100), 100 * unit) * unit;
    }

    public static long amountDue(long total, long discount, long previousDebt) {
        return total - discount + previousDebt;
    }

    /** Rounds half up to a multiple of unit (half away from zero for negative values). */
    public static long round(long value, long unit) {
        return roundDiv(value, unit) * unit;
    }

    /** numerator / denominator rounded half away from zero; denominator > 0. */
    static long roundDiv(long numerator, long denominator) {
        long abs = Math.abs(numerator);
        long q = (abs + denominator / 2) / denominator;
        return numerator < 0 ? -q : q;
    }
}
