package com.valeerp.integration;

import java.util.Collection;
import java.util.Map;

/** Consulta qué sugerencias ya originaron un requerimiento de compra pendiente. */
public interface ReplenishmentConversionPort {

    /** Mapa regla → requerimiento pendiente. */
    Map<Long, Long> pendingRequirements(Collection<Long> ruleIds);
}
