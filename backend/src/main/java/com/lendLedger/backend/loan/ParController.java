package com.lendLedger.backend.loan;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/dashboard")
class ParController {

    private final ParService service;

    ParController(ParService service) {
        this.service = service;
    }

    @GetMapping("/par")
    @PreAuthorize("hasAuthority('REPORT_VIEW')")
    ParDtos.Par par() {
        return service.par();
    }
}