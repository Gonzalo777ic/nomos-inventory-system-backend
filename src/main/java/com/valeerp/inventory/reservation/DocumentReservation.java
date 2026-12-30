package com.valeerp.inventory.reservation;

import com.valeerp.kernel.company.CompanyScopedEntity;
import com.valeerp.inventory.service.model.InventoryItem;
import com.valeerp.kernel.DomainException;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** Reserva de stock identificada por el documento de origen (venta o ticket POS). */
@Entity
@Table(name = "document_stock_reservations",
        uniqueConstraints = @UniqueConstraint(name = "document_stock_reservations_ref_uk",
                columnNames = {"reference_service", "reference_id"}),
        indexes = @Index(name = "document_stock_reservations_expiry_idx", columnList = "status, expires_at"))
public class DocumentReservation extends CompanyScopedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    private long version;

    @Column(name = "reference_service", nullable = false, length = 40)
    private String referenceService;

    @Column(name = "reference_id", nullable = false)
    private Long referenceId;

    @Column(name = "warehouse_id")
    private Long warehouseId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private DocumentReservationStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "closed_at")
    private Instant closedAt;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "document_stock_reservation_lines",
            joinColumns = @JoinColumn(name = "reservation_id"),
            indexes = @Index(name = "document_stock_reservation_lines_idx", columnList = "reservation_id"))
    @OrderColumn(name = "line_index")
    private List<DocumentReservationLine> lines = new ArrayList<>();

    protected DocumentReservation() {
    }

    static DocumentReservation hold(String referenceService, Long referenceId, Long warehouseId,
                                    Instant now, Instant expiresAt) {
        DocumentReservation reservation = new DocumentReservation();
        reservation.referenceService = referenceService;
        reservation.referenceId = referenceId;
        reservation.warehouseId = warehouseId;
        reservation.status = DocumentReservationStatus.HELD;
        reservation.createdAt = now;
        reservation.expiresAt = expiresAt;
        return reservation;
    }

    /** Marca liberada una clave que aún no existe para impedir una reserva tardía. */
    static DocumentReservation tombstone(String referenceService, Long referenceId, Instant now) {
        DocumentReservation reservation = hold(referenceService, referenceId, null, now, now);
        reservation.close(DocumentReservationStatus.RELEASED, now);
        return reservation;
    }

    void allocate(InventoryItem quant, int quantity) {
        if (status != DocumentReservationStatus.HELD) {
            throw new DomainException("La reserva ya no admite asignaciones");
        }
        lines.add(new DocumentReservationLine(quant.getId(), quant.getProduct().getId(),
                quant.getLotNumber(), quantity));
    }

    void confirm() {
        if (status == DocumentReservationStatus.HELD) {
            status = DocumentReservationStatus.CONFIRMED;
        }
    }

    void consume(Instant now) {
        requireActive();
        close(DocumentReservationStatus.CONSUMED, now);
    }

    void consumeExpired(Instant now) {
        if (status != DocumentReservationStatus.EXPIRED) {
            throw new DomainException("La reserva no está caducada");
        }
        close(DocumentReservationStatus.CONSUMED, now);
    }

    void abandon(Instant now) {
        if (status != DocumentReservationStatus.EXPIRED) {
            throw new DomainException("La reserva no está caducada");
        }
        close(DocumentReservationStatus.RELEASED, now);
    }

    void release(Instant now) {
        requireActive();
        close(DocumentReservationStatus.RELEASED, now);
    }

    void expire(Instant now) {
        if (status != DocumentReservationStatus.HELD) {
            throw new DomainException("Solo caduca una reserva sin confirmar");
        }
        close(DocumentReservationStatus.EXPIRED, now);
    }

    private void requireActive() {
        if (!status.active()) {
            throw new DomainException("La reserva de stock no está activa");
        }
    }

    private void close(DocumentReservationStatus next, Instant now) {
        status = next;
        closedAt = now;
    }

    public Long getId() {
        return id;
    }

    public String getReferenceService() {
        return referenceService;
    }

    public Long getReferenceId() {
        return referenceId;
    }

    public Long getWarehouseId() {
        return warehouseId;
    }

    public DocumentReservationStatus getStatus() {
        return status;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public List<DocumentReservationLine> getLines() {
        return Collections.unmodifiableList(lines);
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof DocumentReservation r && id != null && id.equals(r.id));
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }
}
