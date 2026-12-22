package com.lendLedger.backend.loan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

class BorrowerRiskCalculatorTest {

    private static BorrowerRiskCalculator.ClosedLoan closed(int principal, long daysLate, boolean rolled) {
        return new BorrowerRiskCalculator.ClosedLoan(BigDecimal.valueOf(principal), daysLate, rolled);
    }

    private static BorrowerRiskCalculator.OpenLoan open(int principalOwed, int totalOwed, long daysOverdue) {
        return new BorrowerRiskCalculator.OpenLoan(BigDecimal.valueOf(principalOwed), BigDecimal.valueOf(totalOwed), daysOverdue);
    }

    private static void sameAmount(String expected, BigDecimal actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual), "expected " + expected + " but was " + actual);
    }

    @Test
    void borrowerWithNoLoansIsNewWithNoLimit() {
        BorrowerRiskDtos.BorrowerRisk r = BorrowerRiskCalculator.assess(List.of(), List.of());
        assertEquals("NEW", r.tier());
        assertNull(r.suggestedLimit());
    }

    @Test
    void paidOffOnTimeIsGoodAndLimitIsOnePointFiveTimesTheLargestLoan() {
        BorrowerRiskDtos.BorrowerRisk r = BorrowerRiskCalculator.assess(
                List.of(closed(10_000, -2, false), closed(8_000, 0, false)), List.of());
        assertEquals("GOOD", r.tier());
        assertEquals(2, r.history().paidOffOnTime());
        sameAmount("15000", r.suggestedLimit());
    }

    @Test
    void limitIsReducedByPrincipalStillOwed() {
        BorrowerRiskDtos.BorrowerRisk r = BorrowerRiskCalculator.assess(
                List.of(closed(10_000, 0, false)), List.of(open(3_000, 3_500, 0)));
        assertEquals("GOOD", r.tier());
        sameAmount("12000", r.suggestedLimit());   // 15,000 less 3,000
    }

    @Test
    void oneLatePaymentIsWatchAndLimitDoesNotGrow() {
        BorrowerRiskDtos.BorrowerRisk r = BorrowerRiskCalculator.assess(List.of(closed(10_000, 5, false)), List.of());
        assertEquals("WATCH", r.tier());
        sameAmount("10000", r.suggestedLimit());
    }

    @Test
    void overdueByExactlyThirtyDaysIsWatchAndThirtyOneIsHighRisk() {
        assertEquals("WATCH", BorrowerRiskCalculator.assess(List.of(), List.of(open(5_000, 6_000, 30))).tier());
        BorrowerRiskDtos.BorrowerRisk r = BorrowerRiskCalculator.assess(List.of(), List.of(open(5_000, 6_000, 31)));
        assertEquals("HIGH_RISK", r.tier());
        assertNull(r.suggestedLimit());
    }

    @Test
    void repeatedLongLatenessIsHighRisk() {
        assertEquals("HIGH_RISK", BorrowerRiskCalculator.assess(
                List.of(closed(5_000, 40, false), closed(5_000, 3, false)), List.of()).tier());
    }

    @Test
    void rolloverIsInformationOnlyWhenSettledOnTime() {
        BorrowerRiskDtos.BorrowerRisk r = BorrowerRiskCalculator.assess(
                List.of(closed(10_000, -1, true), closed(5_000, 0, false)), List.of());
        assertEquals("GOOD", r.tier());
        assertEquals(1, r.history().rolledOver());
        sameAmount("7500", r.suggestedLimit());   // based on the paid-off 5,000 only
    }

    @Test
    void twoOpenLoansAtOnceIsWatch() {
        assertEquals("WATCH", BorrowerRiskCalculator.assess(
                List.of(closed(10_000, 0, false)), List.of(open(1_000, 1_200, 0), open(2_000, 2_400, 0))).tier());
    }
}