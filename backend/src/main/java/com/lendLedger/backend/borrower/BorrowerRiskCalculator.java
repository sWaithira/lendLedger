package com.lendLedger.backend.loan;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Pure rules for the borrower repayment record: no database, no Spring. The same input always gives the same
 * answer, and the answer is advice for the lender, never a decision.
 */
final class BorrowerRiskCalculator {

    /** A finished loan. daysLate is settled date minus (due date + grace); zero or less means on time. */
    record ClosedLoan(BigDecimal principal, long daysLate, boolean rolledOver) { }

    /** An open loan today. daysOverdue is zero or less when it is not overdue. */
    record OpenLoan(BigDecimal principalOwed, BigDecimal totalOwed, long daysOverdue) { }

    // Lender policy. Move these into the lender's settings when a client asks to change them.
    static final long HIGH_RISK_DAYS_OVERDUE = 30;
    static final long HIGH_RISK_WORST_LATE_DAYS = 30;
    static final BigDecimal GOOD_MULTIPLIER = new BigDecimal("1.5");
    static final BigDecimal WATCH_MULTIPLIER = BigDecimal.ONE;
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private BorrowerRiskCalculator() { }

    static BorrowerRiskDtos.BorrowerRisk assess(List<ClosedLoan> closed, List<OpenLoan> open) {
        int paidOff = 0;
        int paidOffOnTime = 0;
        int rolledOver = 0;
        int late = 0;
        long worstLate = 0;
        BigDecimal largestPaidOff = BigDecimal.ZERO;
        for (ClosedLoan c : closed) {
            if (c.rolledOver()) {
                rolledOver++;
            } else {
                paidOff++;
                if (c.daysLate() <= 0) paidOffOnTime++;
                if (c.principal().compareTo(largestPaidOff) > 0) largestPaidOff = c.principal();
            }
            if (c.daysLate() > 0) {
                late++;
                worstLate = Math.max(worstLate, c.daysLate());
            }
        }

        int overdueLoans = 0;
        long worstOverdue = 0;
        BigDecimal owedNow = BigDecimal.ZERO;
        BigDecimal principalOwed = BigDecimal.ZERO;
        for (OpenLoan o : open) {
            owedNow = owedNow.add(o.totalOwed());
            principalOwed = principalOwed.add(o.principalOwed());
            if (o.daysOverdue() > 0) {
                overdueLoans++;
                worstOverdue = Math.max(worstOverdue, o.daysOverdue());
            }
        }

        String tier;
        if (worstOverdue > HIGH_RISK_DAYS_OVERDUE || (late >= 2 && worstLate > HIGH_RISK_WORST_LATE_DAYS)) {
            tier = "HIGH_RISK";
        } else if (overdueLoans > 0 || late > 0 || open.size() >= 2) {
            tier = "WATCH";
        } else if (paidOff >= 1) {
            tier = "GOOD";
        } else {
            tier = "NEW";
        }

        List<String> reasons = new ArrayList<>();
        if (overdueLoans > 0) {
            reasons.add(count(overdueLoans, "loan is", "loans are") + " overdue now, the longest by "
                    + count(worstOverdue, "day", "days") + ".");
        }
        if (late > 0) {
            reasons.add("Paid late on " + late + " of " + closed.size() + " finished "
                    + (closed.size() == 1 ? "loan" : "loans") + ", the worst by "
                    + count(worstLate, "day", "days") + ".");
        }
        if (paidOff > 0 && late == 0) {
            reasons.add("Paid off " + count(paidOff, "loan", "loans") + " with none late.");
        }
        if (rolledOver > 0) {
            reasons.add(count(rolledOver, "loan was", "loans were") + " rolled over (shown for information).");
        }
        if (open.size() >= 2) {
            reasons.add("Has " + open.size() + " open loans at the same time.");
        }
        if ("NEW".equals(tier)) {
            reasons.add("No loan has been paid off yet, so there is no repayment record.");
        }

        BigDecimal limit = null;
        String note;
        if ("HIGH_RISK".equals(tier)) {
            note = "A new loan is not suggested for this borrower right now.";
        } else if ("NEW".equals(tier)) {
            note = "There is no history to base a limit on. Use your own first-loan limit.";
        } else if (largestPaidOff.signum() == 0) {
            note = "No paid-off loan to base a limit on.";
        } else {
            BigDecimal multiplier = "GOOD".equals(tier) ? GOOD_MULTIPLIER : WATCH_MULTIPLIER;
            BigDecimal room = largestPaidOff.multiply(multiplier).subtract(principalOwed).max(BigDecimal.ZERO);
            limit = roundDownTo100(room);
            note = limit.signum() == 0
                    ? "Already at the suggested limit for this borrower."
                    : "Based on the largest loan this borrower has paid off, less what is still owed.";
        }

        return new BorrowerRiskDtos.BorrowerRisk(tier, label(tier), List.copyOf(reasons),
                new BorrowerRiskDtos.History(closed.size(), paidOff, paidOffOnTime, rolledOver, late, worstLate),
                new BorrowerRiskDtos.Current(open.size(), overdueLoans, worstOverdue, owedNow),
                limit, note);
    }

    private static String label(String tier) {
        return switch (tier) {
            case "GOOD" -> "Good record";
            case "WATCH" -> "Watch";
            case "HIGH_RISK" -> "High risk";
            default -> "New: no track record yet";
        };
    }

    private static String count(long n, String one, String many) {
        return n + " " + (n == 1 ? one : many);
    }

    private static BigDecimal roundDownTo100(BigDecimal value) {
        return value.divideToIntegralValue(HUNDRED).multiply(HUNDRED).setScale(0, RoundingMode.DOWN);
    }
}