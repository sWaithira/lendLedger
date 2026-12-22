package com.lendLedger.backend.loan;

import java.util.UUID;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/borrowers")
class BorrowerRiskController {

    private final BorrowerRiskService service;

    BorrowerRiskController(BorrowerRiskService service) {
        this.service = service;
    }

    @GetMapping("/{id}/risk")
    @PreAuthorize("hasAuthority('BORROWER_READ')")
    BorrowerRiskDtos.BorrowerRisk risk(@PathVariable UUID id) {
        return service.risk(id);
    }
}