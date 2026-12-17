package com.lendLedger.backend.loan;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

class ParCalculatorTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 20);

    private static ParCalculator.Input loan(int amount, long daysPastDue) {
        BigDecimal a = BigDecimal.valueOf(amount);
        return new ParCalculator.Input(a, a, daysPastDue);
    }

    private static void same(String expected, BigDecimal actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual), "expected " + expected + " but was " + actual);
    }

    @Test
    void emptyPortfolioHasZeroParAndNoDivisionByZero() {
        ParDtos.Par par = ParCalculator.compute(TODAY, List.of());
        assertEquals(0, par.activeLoans());
        same("0", par.par1());
        same("0", par.par30());
        same("0", par.par90());
    }

    @Test
    void bucketEdgesFallInTheRightRange() {
        assertEquals(0, ParCalculator.bucketIndex(1));
        assertEquals(0, ParCalculator.bucketIndex(30));
        assertEquals(1, ParCalculator.bucketIndex(31));
        assertEquals(1, ParCalculator.bucketIndex(60));
        assertEquals(2, ParCalculator.bucketIndex(61));
        assertEquals(2, ParCalculator.bucketIndex(90));
        assertEquals(3, ParCalculator.bucketIndex(91));
    }

    @Test
    void currentLoansCountInThePortfolioButNotAsAtRisk() {
        ParDtos.Par par = ParCalculator.compute(TODAY, List.of(loan(10_000, 0), loan(5_000, 0)));
        assertEquals(2, par.activeLoans());
        assertEquals(0, par.overdueLoans());
        same("15000", par.grossPrincipal());
        same("0", par.par1());
    }

    @Test
    void parIsOverdueOutstandingPrincipalOverGrossOutstandingPrincipal() {
        ParDtos.Par par = ParCalculator.compute(TODAY, List.of(
                loan(10_000, 0), loan(2_000, 10), loan(3_000, 45), loan(1_000, 100)));
        assertEquals(4, par.activeLoans());
        assertEquals(3, par.overdueLoans());
        same("16000", par.grossPrincipal());
        same("37.5", par.par1());   // 6,000 / 16,000
        same("25.0", par.par30());  // 4,000 / 16,000 (more than 30 days)
        same("6.3", par.par90());   // 1,000 / 16,000 = 6.25, rounded half up
        assertEquals(1, par.buckets().get(0).loans());
        assertEquals(1, par.buckets().get(1).loans());
        assertEquals(0, par.buckets().get(2).loans());
        assertEquals(1, par.buckets().get(3).loans());
    }
}