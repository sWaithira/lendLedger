package com.lendLedger.backend.loan;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class ParDtos {

    private ParDtos() { }

    /** Open loans that are within one range of days past due. */
    public record Bucket(String label, long loans, BigDecimal principal, BigDecimal totalOwed) { }

    /**
     * Portfolio at risk as of a date. par1, par30 and par90 are percentages (one decimal) of the open
     * principal that is more than 0, 30 or 90 days past due.
     */
    public record Par(LocalDate asOf, long activeLoans, BigDecimal grossPrincipal, BigDecimal grossOwed,
                      long overdueLoans, List<Bucket> buckets,
                      BigDecimal par1, BigDecimal par30, BigDecimal par90) { }
}