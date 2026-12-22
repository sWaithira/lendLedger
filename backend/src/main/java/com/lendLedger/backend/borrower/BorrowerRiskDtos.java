package com.lendLedger.backend.loan;

import java.math.BigDecimal;
import java.util.List;

public final class BorrowerRiskDtos {

    private BorrowerRiskDtos() { }

    /** What the borrower has done on loans that are finished. */
    public record History(int completedLoans, int paidOff, int paidOffOnTime, int rolledOver,
                          int paidLate, long worstDaysLate) { }

    /** What the borrower owes this lender today. */
    public record Current(int openLoans, int overdueLoans, long worstDaysOverdue, BigDecimal owedNow) { }

    /**
     * Advisory only. tier is NEW, GOOD, WATCH or HIGH_RISK. suggestedLimit is null when no limit is suggested;
     * limitNote says why or what it is based on.
     */
    public record BorrowerRisk(String tier, String label, List<String> reasons, History history, Current current,
                               BigDecimal suggestedLimit, String limitNote) { }
}