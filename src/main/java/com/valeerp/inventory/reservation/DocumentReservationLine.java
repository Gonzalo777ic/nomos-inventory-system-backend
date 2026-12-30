package com.valeerp.inventory.reservation;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** Lote nombrado que queda asignado a un documento. */
@Embeddable
public class DocumentReservationLine {

    @Column(name = "quant_id", nullable = false)
    private Long quantId;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(name = "lot_number")
    private String lotNumber;

    @Column(nullable = false)
    private int quantity;

    protected DocumentReservationLine() {
    }

    DocumentReservationLine(Long quantId, Long productId, String lotNumber, int quantity) {
        this.quantId = quantId;
        this.productId = productId;
        this.lotNumber = lotNumber;
        this.quantity = quantity;
    }

    public Long getQuantId() {
        return quantId;
    }

    public Long getProductId() {
        return productId;
    }

    public String getLotNumber() {
        return lotNumber;
    }

    public int getQuantity() {
        return quantity;
    }
}
