package com.valeerp.procurement;

import com.valeerp.procurement.PurchaseReportDtos.Filter;
import com.valeerp.procurement.PurchaseReportDtos.Grouping;
import com.valeerp.procurement.PurchaseReportDtos.Report;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/procurement/reports")
public class PurchaseReportController {

    private final PurchaseReportService service;

    public PurchaseReportController(PurchaseReportService service) {
        this.service = service;
    }

    @GetMapping("/purchases")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_COMPRAS')")
    public Report purchases(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Long supplierId,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Grouping grouping) {
        return service.build(new Filter(from, to, supplierId, categoryId, grouping));
    }
}
