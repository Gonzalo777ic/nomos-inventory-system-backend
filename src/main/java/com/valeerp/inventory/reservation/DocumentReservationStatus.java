package com.valeerp.inventory.reservation;

public enum DocumentReservationStatus {
    /** Reservada mientras el documento de origen aún puede revertirse. */
    HELD,
    /** El documento de origen quedó confirmado; espera el consumo. */
    CONFIRMED,
    CONSUMED,
    RELEASED,
    EXPIRED;

    public boolean active() {
        return this == HELD || this == CONFIRMED;
    }
}
