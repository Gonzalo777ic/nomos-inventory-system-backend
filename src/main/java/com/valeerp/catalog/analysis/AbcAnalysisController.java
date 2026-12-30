package com.valeerp.catalog.analysis;

import com.valeerp.catalog.CatalogAccess;
import com.valeerp.catalog.analysis.AbcDtos.Report;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/catalog/abc")
public class AbcAnalysisController {

    private final AbcAnalysisService service;

    public AbcAnalysisController(AbcAnalysisService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize(CatalogAccess.ANALYSTS)
    public Report analyze(@RequestParam(required = false) Integer days) {
        return service.analyze(days);
    }
}
