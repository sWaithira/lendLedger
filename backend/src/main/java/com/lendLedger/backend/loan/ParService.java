package com.lendLedger.backend.loan;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.lendLedger.backend.common.TenantClock;
import com.lendLedger.backend.finance.BalanceComponent;
import com.lendLedger.backend.finance.ChargeAssessor;
import com.lendLedger.backend.finance.LedgerBalance;
import com.lendLedger.backend.finance.LoanTerms;
import com.lendLedger.backend.finance.Outstanding;
import com.lendLedger.backend.security.CurrentUser;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class ParService {

    private static final int PAGE = 100;

    private final LoanRepository loans;
    private final TenantClock clock;

    ParService(LoanRepository loans, TenantClock clock) {
        this.loans = loans;
        this.clock = clock;
    }

    /** Portfolio at risk today, for the signed-in lender's open loans only (tenant from the session). */
    @Transactional(readOnly = true)
    ParDtos.Par par() {
        UUID tenantId = CurrentUser.tenantId();
        LocalDate today = clock.today();

        List<ParCalculator.Input> inputs = new ArrayList<>();
        long open = loans.count(tenantId, null, "ACTIVE");
        for (int offset = 0; offset < open; offset += PAGE) {
            List<LoanRow> page = loans.list(tenantId, null, "ACTIVE", PAGE, offset);
            Map<UUID, Map<BalanceComponent, BigDecimal>> allocated =
                    loans.allocatedNet(tenantId, page.stream().map(LoanRow::id).toList());
            for (LoanRow row : page) {
                LoanTerms terms = row.terms();
                Outstanding owed = LedgerBalance.compute(terms, ChargeAssessor.assess(terms, today),
                        allocated.getOrDefault(row.id(), Map.of()));
                inputs.add(new ParCalculator.Input(owed.principal(), owed.total(),
                        ChargeAssessor.daysPastDue(terms, today)));
            }
        }
        return ParCalculator.compute(today, inputs);
    }
}