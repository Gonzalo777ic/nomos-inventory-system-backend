package com.valeerp.audit;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/audit/history")
public class AuditHistoryController {

    private static final String READERS =
            "hasAnyAuthority('ROLE_ADMIN', 'ROLE_VENDOR', 'ROLE_AUDITOR', 'ROLE_INVENTORY_MANAGER', 'ROLE_COMPRAS')";

    private final AuditHistoryService service;

    public AuditHistoryController(AuditHistoryService service) {
        this.service = service;
    }

    @GetMapping("/{entityType}/{entityId}")
    @PreAuthorize(READERS)
    public List<AuditHistoryService.Entry> history(@PathVariable AuditEntityType entityType,
                                                   @PathVariable Long entityId) {
        return service.history(entityType, entityId);
    }
}
