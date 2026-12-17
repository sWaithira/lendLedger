package com.lendLedger.backend.loan;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Pure arithmetic for portfolio at risk: no database, no Spring, same input always gives the same report. */
final class ParCalculator {

    /** One open loan: what is still owed and how many days it is past due (0 or less means not overdue). */
    record Input(BigDecimal principal, BigDecimal totalOwed, long daysPastDue) { }

    private static final String[] LABELS = {"1-30 days", "31-60 days", "61-90 days", "Over 90 days"};

    private ParCalculator() { }

    static ParDtos.Par compute(LocalDate asOf, List<Input> loans) {
        long[] count = new long[4];
        BigDecimal[] principal = zeros();
        BigDecimal[] owed = zeros();
        BigDecimal grossPrincipal = BigDecimal.ZERO;
        BigDecimal grossOwed = BigDecimal.ZERO;

        for (Input l : loans) {
            grossPrincipal = grossPrincipal.add(l.principal());
            grossOwed = grossOwed.add(l.totalOwed());
            if (l.daysPastDue() <= 0) continue;
            int i = bucketIndex(l.daysPastDue());
            count[i]++;
            principal[i] = principal[i].add(l.principal());
            owed[i] = owed[i].add(l.totalOwed());
        }

        List<ParDtos.Bucket> buckets = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            buckets.add(new ParDtos.Bucket(LABELS[i], count[i], principal[i], owed[i]));
        }
        BigDecimal over0 = principal[0].add(principal[1]).add(principal[2]).add(principal[3]);
        BigDecimal over30 = principal[1].add(principal[2]).add(principal[3]);
        BigDecimal over90 = principal[3];
        long overdueLoans = count[0] + count[1] + count[2] + count[3];

        return new ParDtos.Par(asOf, loans.size(), grossPrincipal, grossOwed, overdueLoans, buckets,
                percent(over0, grossPrincipal), percent(over30, grossPrincipal), percent(over90, grossPrincipal));
    }

    static int bucketIndex(long daysPastDue) {
        if (daysPastDue <= 30) return 0;
        if (daysPastDue <= 60) return 1;
        if (daysPastDue <= 90) return 2;
        return 3;
    }

    private static BigDecimal percent(BigDecimal part, BigDecimal whole) {
        if (whole.signum() == 0) return BigDecimal.ZERO.setScale(1);
        return part.multiply(BigDecimal.valueOf(100)).divide(whole, 1, RoundingMode.HALF_UP);
    }

    private static BigDecimal[] zeros() {
        return new BigDecimal[] {BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO};
    }
}