package com.valeerp.inventory.transfer;

import com.valeerp.kernel.company.CompanyScopedEntity;
import com.valeerp.kernel.DomainException;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Transferencia entre almacenes: borrador → enviada → en tránsito → recibida. */
@Entity
@Table(name = "warehouse_transfers")
public class WarehouseTransfer extends CompanyScopedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 40)
    private String code;

    @Column(name = "source_warehouse_id", nullable = false)
    private Long sourceWarehouseId;

    @Column(name = "destination_warehouse_id", nullable = false)
    private Long destinationWarehouseId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private WarehouseTransferStatus status;

    @Column(length = 255)
    private String notes;

    @Column(name = "carrier_reference", length = 120)
    private String carrierReference;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "created_by", length = 120)
    private String createdBy;

    @Column(name = "sent_at")
    private Instant sentAt;

    @Column(name = "in_transit_at")
    private Instant inTransitAt;

    @Column(name = "received_at")
    private Instant receivedAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @OneToMany(mappedBy = "transfer", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @OrderBy("id ASC")
    private List<WarehouseTransferLine> lines = new ArrayList<>();

    protected WarehouseTransfer() {
    }

    public static WarehouseTransfer draft(String code, Long sourceWarehouseId, Long destinationWarehouseId,
                                          String notes, String actor, Instant when) {
        if (code == null || code.isBlank()) {
            throw new DomainException("El código de la transferencia es obligatorio");
        }
        if (sourceWarehouseId == null || destinationWarehouseId == null) {
            throw new DomainException("La transferencia exige almacén origen y destino");
        }
        if (sourceWarehouseId.equals(destinationWarehouseId)) {
            throw new DomainException("El almacén destino debe ser distinto del origen");
        }
        WarehouseTransfer transfer = new WarehouseTransfer();
        transfer.code = code.trim().toUpperCase();
        transfer.sourceWarehouseId = sourceWarehouseId;
        transfer.destinationWarehouseId = destinationWarehouseId;
        transfer.notes = notes == null || notes.isBlank() ? null : notes.trim();
        transfer.status = WarehouseTransferStatus.DRAFT;
        transfer.createdAt = when;
        transfer.createdBy = actor;
        return transfer;
    }

    public WarehouseTransferLine addLine(Long productId, int quantity, Long sourceQuantId,
                                         Long sourceLocationId, Long destinationLocationId) {
        require(WarehouseTransferStatus.DRAFT);
        WarehouseTransferLine line = WarehouseTransferLine.open(this, productId, quantity, sourceQuantId,
                sourceLocationId, destinationLocationId);
        lines.add(line);
        return line;
    }

    public void send(Instant when) {
        require(WarehouseTransferStatus.DRAFT);
        if (lines.isEmpty()) {
            throw new DomainException("La transferencia exige al menos una línea");
        }
        this.status = WarehouseTransferStatus.SENT;
        this.sentAt = when;
    }

    public void markInTransit(String carrierReference, Instant when) {
        require(WarehouseTransferStatus.SENT);
        this.carrierReference = carrierReference == null || carrierReference.isBlank() ? null : carrierReference.trim();
        this.status = WarehouseTransferStatus.IN_TRANSIT;
        this.inTransitAt = when;
    }

    public void receive(Instant when) {
        require(WarehouseTransferStatus.IN_TRANSIT);
        this.status = WarehouseTransferStatus.RECEIVED;
        this.receivedAt = when;
    }

    public void cancel(Instant when) {
        if (status == WarehouseTransferStatus.RECEIVED || status == WarehouseTransferStatus.CANCELLED) {
            throw new DomainException("No se anula una transferencia recibida o ya anulada");
        }
        this.status = WarehouseTransferStatus.CANCELLED;
        this.cancelledAt = when;
    }

    public boolean holdsTransitStock() {
        return status == WarehouseTransferStatus.SENT || status == WarehouseTransferStatus.IN_TRANSIT;
    }

    private void require(WarehouseTransferStatus expected) {
        if (status != expected) {
            throw new DomainException("La transferencia debe estar en " + expected + " (actual: " + status + ")");
        }
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public Long getSourceWarehouseId() {
        return sourceWarehouseId;
    }

    public Long getDestinationWarehouseId() {
        return destinationWarehouseId;
    }

    public WarehouseTransferStatus getStatus() {
        return status;
    }

    public String getNotes() {
        return notes;
    }

    public String getCarrierReference() {
        return carrierReference;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public Instant getSentAt() {
        return sentAt;
    }

    public Instant getInTransitAt() {
        return inTransitAt;
    }

    public Instant getReceivedAt() {
        return receivedAt;
    }

    public Instant getCancelledAt() {
        return cancelledAt;
    }

    public List<WarehouseTransferLine> getLines() {
        return Collections.unmodifiableList(lines);
    }
}
