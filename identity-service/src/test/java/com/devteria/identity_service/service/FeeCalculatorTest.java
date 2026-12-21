package com.devteria.identity_service.service;

import com.devteria.identity_service.service.FeeCalculator.Charge;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Phase 4 criterion 7: the formula (discount, proration, previous debt) in whole đồng. */
@DisplayName("Fee formula (integers only)")
class FeeCalculatorTest {
    static final long UNIT = 1000;

    @Test
    void fullMonthIsTheMonthlyPrice() {
        Charge c = FeeCalculator.monthly(1_200_000, 13, 13, 0, UNIT);
        assertThat(c.amount()).isEqualTo(1_200_000);
        assertThat(c.discount()).isZero();
    }

    @Test
    void joiningMidMonthIsProratedBySessionsLeft() {
        // 7 of 13 sessions left: 1.200.000 × 7 / 13 = 646.153,8 → 646.000
        Charge c = FeeCalculator.monthly(1_200_000, 7, 13, 0, UNIT);
        assertThat(c.billable()).isEqualTo(7);
        assertThat(c.amount()).isEqualTo(646_000);
    }

    @Test
    void cancelledSessionLowersTheMonthAndNeverExceedsThePrice() {
        assertThat(FeeCalculator.monthly(1_200_000, 12, 13, 0, UNIT).amount()).isEqualTo(1_108_000); // 1.107.692,3
        // A makeup for the whole class on top of the schedule doesn't push it past the monthly price.
        assertThat(FeeCalculator.monthly(1_200_000, 14, 13, 0, UNIT).amount()).isEqualTo(1_200_000);
        assertThat(FeeCalculator.monthly(1_200_000, 0, 13, 0, UNIT).amount()).isZero();
        assertThat(FeeCalculator.monthly(1_200_000, 3, 0, 0, UNIT).amount()).isZero();
    }

    @Test
    void discountIsRoundedToThousands() {
        Charge c = FeeCalculator.monthly(1_250_000, 13, 13, 15, UNIT);
        assertThat(c.discount()).isEqualTo(188_000); // 187.500 rounds half up
        assertThat(c.net()).isEqualTo(1_062_000);
        assertThat(FeeCalculator.discountOf(1_000_000, 100, UNIT)).isEqualTo(1_000_000);
        assertThat(FeeCalculator.discountOf(1_000_000, 0, UNIT)).isZero();
    }

    @Test
    void perSessionSumsEachSessionsPrice() {
        Charge c = FeeCalculator.perSession(List.of(150_000L, 150_000L, 180_000L), 10, UNIT);
        assertThat(c.billable()).isEqualTo(3);
        assertThat(c.amount()).isEqualTo(480_000);
        assertThat(c.discount()).isEqualTo(48_000);
        assertThat(FeeCalculator.perSession(List.of(), 10, UNIT).amount()).isZero();
    }

    @Test
    void amountDueAddsPreviousDebtOrCredit() {
        assertThat(FeeCalculator.amountDue(2_400_000, 180_000, 500_000)).isEqualTo(2_720_000);
        assertThat(FeeCalculator.amountDue(1_200_000, 0, -92_000)).isEqualTo(1_108_000);
    }

    @Test
    void roundingIsHalfAwayFromZero() {
        assertThat(FeeCalculator.round(1_499, UNIT)).isEqualTo(1_000);
        assertThat(FeeCalculator.round(1_500, UNIT)).isEqualTo(2_000);
        assertThat(FeeCalculator.round(-1_500, UNIT)).isEqualTo(-2_000);
        assertThat(FeeCalculator.round(-1_499, UNIT)).isEqualTo(-1_000);
    }
}
