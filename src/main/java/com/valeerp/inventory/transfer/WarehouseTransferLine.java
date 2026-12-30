package com.valeerp.inventory.transfer;

import com.valeerp.kernel.company.CompanyScopedEntity;
import com.valeerp.inventory.service.model.InventoryItem;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDate;

@Entity
@Table(name = "warehouse_transfer_lines")
public class WarehouseTransferLine extends CompanyScopedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "transfer_id", nullable = false)
    private WarehouseTransfer transfer;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "source_quant_id")
    private Long sourceQuantId;

    @Column(name = "source_location_id")
    private Long sourceLocationId;

    @Column(name = "destination_location_id")
    private Long destinationLocationId;

    @Column(name = "lot_number", length = 80)
    private String lotNumber;

    @Column(name = "serial_number", length = 120)
    private String serialNumber;

    @Column(name = "expiration_date")
    private LocalDate expirationDate;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "amount", column = @Column(name = "unit_cost", precision = 19, scale = 2)),
            @AttributeOverride(name = "currencyCode", column = @Column(name = "unit_cost_currency", length = 3))
    })
    private Money unitCost;

    protected WarehouseTransferLine() {
    }

    static WarehouseTransferLine open(WarehouseTransfer transfer, Long productId, int quantity, Long sourceQuantId,
                                      Long sourceLocationId, Long destinationLocationId) {
        if (productId == null) {
            throw new DomainException("La línea exige producto");
        }
        if (quantity <= 0) {
            throw new DomainException("La cantidad de la línea debe ser mayor que cero");
        }
        WarehouseTransferLine line = new WarehouseTransferLine();
        line.transfer = transfer;
        line.productId = productId;
        line.quantity = quantity;
        line.sourceQuantId = sourceQuantId;
        line.sourceLocationId = sourceLocationId;
        line.destinationLocationId = destinationLocationId;
        return line;
    }

    void dispatch(InventoryItem quant, int dispatched, Money cost) {
        this.sourceQuantId = quant.getId();
        this.sourceLocationId = quant.getInternalLocationId();
        this.lotNumber = quant.getLotNumber();
        this.serialNumber = quant.getSerialNumber();
        this.expirationDate = quant.getExpirationDate();
        this.quantity = dispatched;
        this.unitCost = cost;
    }

    void receiveInto(Long locationId) {
        this.destinationLocationId = locationId;
    }

    public Long getId() {
        return id;
    }

    public Long getProductId() {
        return productId;
    }

    public int getQuantity() {
        return quantity;
    }

    public Long getSourceQuantId() {
        return sourceQuantId;
    }

    public Long getSourceLocationId() {
        return sourceLocationId;
    }

    public Long getDestinationLocationId() {
        return destinationLocationId;
    }

    public String getLotNumber() {
        return lotNumber;
    }

    public String getSerialNumber() {
        return serialNumber;
    }

    public LocalDate getExpirationDate() {
        return expirationDate;
    }

    public Money getUnitCost() {
        return unitCost;
    }
}
