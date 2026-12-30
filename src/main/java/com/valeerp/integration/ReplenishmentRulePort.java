package com.valeerp.integration;

import java.util.Optional;

/** Consulta la regla de reabastecimiento que origina una línea de requerimiento. */
public interface ReplenishmentRulePort {

    /** Bloquea la regla hasta el fin de la transacción y devuelve su producto. */
    Optional<Long> lockProductOf(Long reorderRuleId);
}
