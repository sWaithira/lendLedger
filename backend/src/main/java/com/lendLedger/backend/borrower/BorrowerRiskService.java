package com.lendLedger.backend.loan;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.lendLedger.backend.common.ApiException;
import com.lendLedger.backend.common.TenantClock;
import com.lendLedger.backend.finance.BalanceComponent;
import com.lendLedger.backend.finance.ChargeAssessor;
import com.lendLedger.backend.finance.LedgerBalance;
import com.lendLedger.backend.finance.LoanTerms;
import com.lendLedger.backend.finance.Outstanding;
import com.lendLedger.backend.security.CurrentUser;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BorrowerRiskService {

    private static final int PAGE = 100;

    private final LoanRepository loans;
    private final BorrowerRiskRepository riskRepository;
    private final TenantClock clock;

    BorrowerRiskService(LoanRepository loans, BorrowerRiskRepository riskRepository, TenantClock clock) {
        this.loans = loans;
        this.riskRepository = riskRepository;
        this.clock = clock;
    }

    /** The signed-in lender's own record of one borrower. Another lender's borrower gives the same 404 as a missing one. */
    @Transactional(readOnly = true)
    public BorrowerRiskDtos.BorrowerRisk risk(UUID borrowerId) {
        UUID tenantId = CurrentUser.tenantId();
        loans.borrowerStatus(tenantId, borrowerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "borrower_not_found", "Borrower not found"));
        LocalDate today = clock.today();
        Set<UUID> rolled = riskRepository.rolledOverLoanIds(tenantId, borrowerId);

        List<LoanRow> all = new ArrayList<>();
        long total = loans.count(tenantId, borrowerId, null);
        for (int offset = 0; offset < total; offset += PAGE) {
            all.addAll(loans.list(tenantId, borrowerId, null, PAGE, offset));
        }

        List<BorrowerRiskCalculator.ClosedLoan> closed = new ArrayList<>();
        List<LoanRow> active = new ArrayList<>();
        for (LoanRow row : all) {
            if ("ACTIVE".equals(row.status())) {
                active.add(row);
            } else if ("COMPLETED".equals(row.status()) && row.settledOn() != null) {
                // Overdue starts after due date + grace, the same rule the Overdue page uses.
                LocalDate graceEnd = row.dueDate().plusDays(row.graceDays());
                closed.add(new BorrowerRiskCalculator.ClosedLoan(row.principal(),
                        ChronoUnit.DAYS.between(graceEnd, row.settledOn()), rolled.contains(row.id())));
            }
        }

        Map<UUID, Map<BalanceComponent, BigDecimal>> allocated =
                loans.allocatedNet(tenantId, active.stream().map(LoanRow::id).toList());
        List<BorrowerRiskCalculator.OpenLoan> open = new ArrayList<>();
        for (LoanRow row : active) {
            LoanTerms terms = row.terms();
            Outstanding owed = LedgerBalance.compute(terms, ChargeAssessor.assess(terms, today),
                    allocated.getOrDefault(row.id(), Map.of()));
            long daysOverdue = 0;
            if (ChargeAssessor.isOverdue(terms, today)) {
                LocalDate graceEnd = row.dueDate().plusDays(row.graceDays());
                daysOverdue = Math.max(1, ChronoUnit.DAYS.between(graceEnd, today));
            }
            open.add(new BorrowerRiskCalculator.OpenLoan(owed.principal(), owed.total(), daysOverdue));
        }
        return BorrowerRiskCalculator.assess(closed, open);
    }
}