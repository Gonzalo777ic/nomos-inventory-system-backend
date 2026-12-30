package com.valeerp.mrp;

import com.valeerp.kernel.company.CompanyScopedEntity;
import com.valeerp.kernel.Currency;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import com.valeerp.mrp.BillOfMaterials.TheoreticalNeed;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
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
import java.util.Map;

/**
 * Orden de fabricación (libro). Estados y consumo teórico en el agregado.
 * Consumir/producir no mutan quants aquí: emiten hechos vía puerto (stub).
 */
@Entity
@Table(name = "mrp_manufacturing_orders")
public class ManufacturingOrder extends CompanyScopedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 64)
    private String code;

    @Column(name = "bom_id", nullable = false)
    private Long bomId;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(name = "warehouse_id", nullable = false)
    private Long warehouseId;

    @Column(name = "quantity_to_produce", nullable = false)
    private int quantityToProduce;

    @Column(name = "quantity_produced", nullable = false)
    private int quantityProduced;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ManufacturingOrderStatus status;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "amount", column = @Column(name = "unit_cost", nullable = false, precision = 19, scale = 2)),
            @AttributeOverride(name = "currencyCode", column = @Column(name = "unit_cost_currency", nullable = false, length = 3))
    })
    private Money unitCost;

    @Column(length = 500)
    private String notes;

    @Column(name = "confirmed_at")
    private Instant confirmedAt;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "created_at")
    private Instant createdAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Embedded
    private ManufacturingContext context;

    @OneToMany(mappedBy = "manufacturingOrder", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @OrderBy("id ASC")
    private List<MoComponentLine> componentLines = new ArrayList<>();

    @OneToMany(mappedBy = "manufacturingOrder", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @OrderBy("id ASC")
    private List<MoMaterialEntry> materialEntries = new ArrayList<>();

    protected ManufacturingOrder() {
    }

    public static ManufacturingOrder draft(String code, Long bomId, Long productId, Long warehouseId,
                                           int quantityToProduce, Money unitCost, String notes,
                                           ManufacturingContext context, Instant when) {
        if (code == null || code.isBlank()) {
            throw new DomainException("El código de la OF es obligatorio");
        }
        if (bomId == null || productId == null || warehouseId == null) {
            throw new DomainException("La OF exige BOM, producto y almacén");
        }
        requirePositive(quantityToProduce);
        ManufacturingOrder order = new ManufacturingOrder();
        order.code = code.trim().toUpperCase();
        order.bomId = bomId;
        order.productId = productId;
        order.warehouseId = warehouseId;
        order.quantityToProduce = quantityToProduce;
        order.quantityProduced = 0;
        order.unitCost = unitCost == null ? Money.zero(Currency.PEN) : unitCost;
        order.notes = notes;
        order.context = context;
        order.createdAt = when;
        order.status = ManufacturingOrderStatus.DRAFT;
        return order;
    }

    public void reviseDraft(int quantityToProduce, String notes, ManufacturingContext context) {
        assertStatus(ManufacturingOrderStatus.DRAFT);
        requirePositive(quantityToProduce);
        this.quantityToProduce = quantityToProduce;
        this.notes = notes;
        this.context = context;
    }

    /**
     * Confirma y congela el consumo teórico y el coste planificado de componentes.
     */
    public void confirm(List<TheoreticalNeed> theoretical, Map<Long, Money> componentCosts, Instant when) {
        assertStatus(ManufacturingOrderStatus.DRAFT);
        if (theoretical == null || theoretical.isEmpty()) {
            throw new DomainException("La OF exige consumo teórico de componentes");
        }
        if (!componentLines.isEmpty()) {
            throw new DomainException("El consumo teórico ya fue fijado");
        }
        for (TheoreticalNeed need : theoretical) {
            Money cost = requireCost(componentCosts.get(need.componentProductId()));
            MoComponentLine line = MoComponentLine.planned(need.componentProductId(), need.quantity(), cost);
            line.attach(this);
            componentLines.add(line);
        }
        this.status = ManufacturingOrderStatus.CONFIRMED;
        this.confirmedAt = when;
    }

    public void start(Instant when) {
        assertStatus(ManufacturingOrderStatus.CONFIRMED);
        this.status = ManufacturingOrderStatus.IN_PROGRESS;
        this.startedAt = when;
    }

    /** Completa el coste planificado de líneas confirmadas antes de existir el costeo. */
    public void adoptMissingPlannedCosts(Map<Long, Money> componentCosts) {
        for (MoComponentLine line : componentLines) {
            if (line.getPlannedUnitCost() == null) {
                line.adoptPlannedUnitCost(requireCost(componentCosts.get(line.getProductId())));
            }
        }
    }

    public MoMaterialEntry recordConsumption(Long lineId, int quantity, Money actualUnitCost,
                                             String reason, String actor, Instant when) {
        MoComponentLine line = requireOpenLine(lineId);
        MoMaterialEntry entry = MoMaterialEntry.record(this, line, MoMaterialEntryKind.CONSUMPTION,
                quantity, requireCost(actualUnitCost), reason, actor, when);
        line.addConsumption(quantity);
        materialEntries.add(entry);
        return entry;
    }

    public MoMaterialEntry recordScrap(Long lineId, int quantity, Money actualUnitCost,
                                       String reason, String actor, Instant when) {
        MoComponentLine line = requireOpenLine(lineId);
        MoMaterialEntry entry = MoMaterialEntry.record(this, line, MoMaterialEntryKind.SCRAP,
                quantity, requireCost(actualUnitCost), reason, actor, when);
        line.addScrap(quantity);
        materialEntries.add(entry);
        return entry;
    }

    /** Componentes sin consumo registrado, candidatos a consumir su cantidad teórica. */
    public List<MoComponentLine> pendingConsumption() {
        assertStatus(ManufacturingOrderStatus.IN_PROGRESS);
        if (componentLines.isEmpty()) {
            throw new DomainException("La OF no tiene componentes teóricos");
        }
        if (componentsFullyConsumed()) {
            throw new DomainException("Los componentes ya fueron consumidos");
        }
        return componentLines.stream().filter(line -> !line.isConsumed()).toList();
    }

    /**
     * Registra producción del terminado en el documento (cantidad objetivo completa).
     */
    public void produceFinished(Instant when) {
        assertStatus(ManufacturingOrderStatus.IN_PROGRESS);
        if (!componentsFullyConsumed()) {
            throw new DomainException("Registra el consumo real de todos los componentes antes de producir");
        }
        if (quantityProduced > 0) {
            throw new DomainException("La OF ya registró producción");
        }
        this.quantityProduced = quantityToProduce;
        this.status = ManufacturingOrderStatus.DONE;
        this.completedAt = when;
    }

    public void cancel(Instant when) {
        if (status == ManufacturingOrderStatus.CANCELLED) {
            throw new DomainException("La OF ya está anulada");
        }
        if (status == ManufacturingOrderStatus.DONE) {
            throw new DomainException("No se anula una OF terminada; use reverso de movimientos");
        }
        if (hasMaterialUsage()) {
            throw new DomainException("OF con consumo o merma registrados: no se puede anular");
        }
        this.status = ManufacturingOrderStatus.CANCELLED;
        this.cancelledAt = when;
    }

    public boolean hasMaterialUsage() {
        return componentLines.stream()
                .anyMatch(line -> line.getConsumedQuantity() > 0 || line.getScrappedQuantity() > 0);
    }

    public boolean componentsFullyConsumed() {
        return !componentLines.isEmpty() && componentLines.stream().allMatch(MoComponentLine::isConsumed);
    }

    public MoComponentLine requireLine(Long lineId) {
        for (MoComponentLine line : componentLines) {
            if (line.getId() != null && line.getId().equals(lineId)) {
                return line;
            }
        }
        throw new DomainException("El componente no pertenece a la OF");
    }

    private MoComponentLine requireOpenLine(Long lineId) {
        assertStatus(ManufacturingOrderStatus.IN_PROGRESS);
        return requireLine(lineId);
    }

    private Money requireCost(Money cost) {
        if (cost == null || cost.isNegative()) {
            throw new DomainException("El coste del componente no es válido");
        }
        if (!cost.currency().equals(unitCost.currency())) {
            throw new DomainException("El coste del componente debe usar la moneda de la OF");
        }
        return cost;
    }

    private static void requirePositive(int quantity) {
        if (quantity <= 0) {
            throw new DomainException("La cantidad a fabricar debe ser positiva");
        }
    }

    private void assertStatus(ManufacturingOrderStatus expected) {
        if (status != expected) {
            throw new DomainException("La OF debe estar en estado " + expected + " (actual: " + status + ")");
        }
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public Long getBomId() {
        return bomId;
    }

    public Long getProductId() {
        return productId;
    }

    public Long getWarehouseId() {
        return warehouseId;
    }

    public int getQuantityToProduce() {
        return quantityToProduce;
    }

    public int getQuantityProduced() {
        return quantityProduced;
    }

    public ManufacturingOrderStatus getStatus() {
        return status;
    }

    public Money getUnitCost() {
        return unitCost;
    }

    public String getNotes() {
        return notes;
    }

    public Instant getConfirmedAt() {
        return confirmedAt;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public List<MoComponentLine> getComponentLines() {
        return Collections.unmodifiableList(componentLines);
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getCancelledAt() {
        return cancelledAt;
    }

    public ManufacturingContext getContext() {
        return context == null ? ManufacturingContext.of(null, null, null, null) : context;
    }

    public List<MoMaterialEntry> getMaterialEntries() {
        return Collections.unmodifiableList(materialEntries);
    }
}
