package com.valeerp.collaboration;

import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.security.WritePermission;

import java.util.Locale;

/** Documentos que admiten comentarios y adjuntos. */
public enum CollaborationEntityType {
    PURCHASE_ORDER(WritePermission.PURCHASE_ORDER_READ),
    VENDOR_BILL(WritePermission.PURCHASE_VENDOR_BILL_READ);

    private final WritePermission readPermission;

    CollaborationEntityType(WritePermission readPermission) {
        this.readPermission = readPermission;
    }

    public WritePermission readPermission() {
        return readPermission;
    }

    public static CollaborationEntityType of(String raw) {
        try {
            return valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException | NullPointerException ex) {
            throw new DomainException("Tipo de documento no admitido: " + raw);
        }
    }
}
