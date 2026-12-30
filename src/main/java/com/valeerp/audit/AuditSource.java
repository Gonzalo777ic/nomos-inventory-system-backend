package com.valeerp.audit;

import java.util.List;

/** Historial que un contexto mantiene en su propio libro. */
public interface AuditSource {

    AuditEntityType type();

    List<AuditHistoryService.Entry> history(Long entityId);
}
