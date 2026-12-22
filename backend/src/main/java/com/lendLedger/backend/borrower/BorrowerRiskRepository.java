package com.lendLedger.backend.loan;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Plain SQL for the borrower repayment record. EVERY query filters on tenant_id (ADR-05). */
@Repository
class BorrowerRiskRepository {

    private final JdbcClient jdbc;

    BorrowerRiskRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Loans of this borrower that were closed by rolling the principal into a new loan. */
    Set<UUID> rolledOverLoanIds(UUID tenantId, UUID borrowerId) {
        return new HashSet<>(jdbc.sql("""
                        SELECT l.id FROM loan l
                        WHERE l.tenant_id = :tenant AND l.borrower_id = :borrower
                          AND EXISTS (SELECT 1 FROM loan c
                                      WHERE c.tenant_id = l.tenant_id AND c.rolled_from_loan_id = l.id)
                        """)
                .param("tenant", tenantId)
                .param("borrower", borrowerId)
                .query((rs, i) -> rs.getObject("id", UUID.class))
                .list());
    }
}