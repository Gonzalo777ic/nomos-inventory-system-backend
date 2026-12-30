package com.valeerp.inventory.reservation;

import com.valeerp.inventory.OperationType;
import com.valeerp.inventory.StockReservationService;
import com.valeerp.inventory.reservation.ReservationDtos.ReservationLine;
import com.valeerp.inventory.reservation.ReservationDtos.ReservationRequest;
import com.valeerp.inventory.reservation.ReservationDtos.ReservationResponse;
import com.valeerp.inventory.service.model.Branch;
import com.valeerp.inventory.service.model.InventoryBookRefs;
import com.valeerp.inventory.service.model.Warehouse;
import com.valeerp.inventory.service.repository.BranchRepository;
import com.valeerp.inventory.service.repository.WarehouseRepository;
import com.valeerp.inventory.stock.FefoAllocationService;
import com.valeerp.inventory.stock.FefoPolicy.Allocation;
import com.valeerp.kernel.DomainException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/** Reserva stock por documento de origen y lo consume cuando llega el movimiento. */
@Service
public class DocumentReservationService {

    private final DocumentReservationRepository repository;
    private final StockReservationService quants;
    private final FefoAllocationService fefo;
    private final WarehouseRepository warehouseRepository;
    private final BranchRepository branchRepository;
    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final Duration ttl;

    public DocumentReservationService(DocumentReservationRepository repository, StockReservationService quants,
                                      FefoAllocationService fefo, WarehouseRepository warehouseRepository,
                                      BranchRepository branchRepository, JdbcTemplate jdbc, Clock clock,
                                      @Value("${valeerp.stock.reservation-ttl}") Duration ttl) {
        this.repository = repository;
        this.quants = quants;
        this.fefo = fefo;
        this.warehouseRepository = warehouseRepository;
        this.branchRepository = branchRepository;
        this.jdbc = jdbc;
        this.clock = clock;
        this.ttl = ttl;
    }

    @Transactional
    public ReservationResponse reserve(ReservationRequest request) {
        requireKey(request.referenceService(), request.referenceId());
        lockKey(request.referenceService(), request.referenceId());
        Optional<DocumentReservation> existing =
                repository.findForUpdate(request.referenceService(), request.referenceId());
        if (existing.isPresent()) {
            DocumentReservation reservation = existing.get();
            if (reservation.getStatus() == DocumentReservationStatus.RELEASED
                    || reservation.getStatus() == DocumentReservationStatus.EXPIRED) {
                throw new DomainException("La reserva de stock de este documento ya fue liberada");
            }
            return ReservationResponse.from(reservation);
        }
        if (request.lines() == null || request.lines().isEmpty()) {
            throw new DomainException("La reserva de stock exige al menos una línea");
        }
        Map<Long, Integer> demand = new TreeMap<>();
        for (ReservationLine line : request.lines()) {
            if (line.productId() == null || line.quantity() <= 0) {
                throw new DomainException("Cada línea de reserva exige producto y cantidad positiva");
            }
            if (fefo.tracksInventory(line.productId())) {
                demand.merge(line.productId(), line.quantity(), Integer::sum);
            }
        }
        Long warehouseId = demand.isEmpty() ? null : warehouseOf(request);
        Instant now = clock.instant();
        DocumentReservation reservation = DocumentReservation.hold(request.referenceService(),
                request.referenceId(), warehouseId, now, now.plus(ttl));
        demand.forEach((productId, quantity) -> {
            lockProduct(productId, warehouseId);
            for (Allocation allocation : fefo.allocate(productId, warehouseId, null, quantity,
                    OperationType.DELIVERY, Map.of())) {
                quants.reserveQuant(allocation.quant().getId(), allocation.quantity());
                reservation.allocate(allocation.quant(), allocation.quantity());
            }
        });
        return ReservationResponse.from(repository.save(reservation));
    }

    @Transactional
    public void confirm(String service, Long referenceId) {
        requireKey(service, referenceId);
        repository.findForUpdate(service, referenceId).ifPresent(DocumentReservation::confirm);
    }

    /** Libera la reserva si sigue activa. Devuelve false si ya se consumió. */
    @Transactional
    public boolean release(String service, Long referenceId) {
        requireKey(service, referenceId);
        lockKey(service, referenceId);
        DocumentReservation reservation = repository.findForUpdate(service, referenceId).orElse(null);
        if (reservation == null) {
            repository.save(DocumentReservation.tombstone(service, referenceId, clock.instant()));
            return true;
        }
        if (reservation.getStatus().active()) {
            freeQuants(reservation);
            reservation.release(clock.instant());
        } else if (reservation.getStatus() == DocumentReservationStatus.EXPIRED) {
            reservation.abandon(clock.instant());
        }
        return reservation.getStatus() != DocumentReservationStatus.CONSUMED;
    }

    /**
     * Consume la reserva del documento.
     *
     * @return false si no hay reserva utilizable y el llamador debe descontar sin ella
     */
    @Transactional
    public boolean consume(String service, Long referenceId, OperationType type, String reason) {
        if (!InventoryBookRefs.isSaleDocument(service) || referenceId == null) {
            return false;
        }
        lockKey(service, referenceId);
        DocumentReservation reservation = repository.findForUpdate(service, referenceId).orElse(null);
        if (reservation == null) {
            return false;
        }
        if (reservation.getStatus() == DocumentReservationStatus.EXPIRED) {
            Map<Long, Integer> demand = new TreeMap<>();
            reservation.getLines().forEach(line -> demand.merge(line.getProductId(), line.getQuantity(), Integer::sum));
            demand.forEach((productId, quantity) -> {
                lockProduct(productId, reservation.getWarehouseId());
                fefo.issue(productId, reservation.getWarehouseId(), null, quantity, type, reason, referenceId, service);
            });
            reservation.consumeExpired(clock.instant());
            return true;
        }
        if (reservation.getStatus().active()) {
            lockQuants(reservation);
            for (DocumentReservationLine line : reservation.getLines()) {
                quants.completeReservedIssue(line.getQuantId(), line.getQuantity(), type, reason,
                        referenceId, service);
            }
            reservation.consume(clock.instant());
        }
        return true;
    }

    @Transactional
    public void settleExpired(Long id, boolean sourceCommitted) {
        DocumentReservation reservation = repository.lockById(id).orElse(null);
        if (reservation == null || reservation.getStatus() != DocumentReservationStatus.HELD) {
            return;
        }
        if (sourceCommitted) {
            reservation.confirm();
            return;
        }
        freeQuants(reservation);
        reservation.expire(clock.instant());
    }

    private void freeQuants(DocumentReservation reservation) {
        lockQuants(reservation);
        for (DocumentReservationLine line : reservation.getLines()) {
            quants.releaseQuantReservation(line.getQuantId(), line.getQuantity());
        }
    }

    private void lockProduct(Long productId, Long warehouseId) {
        jdbc.queryForList("SELECT id FROM inventory_items WHERE product_id = ? AND warehouse_id = ? "
                + "ORDER BY id FOR UPDATE", Long.class, productId, warehouseId);
    }

    private void lockQuants(DocumentReservation reservation) {
        reservation.getLines().stream().map(DocumentReservationLine::getQuantId).distinct().sorted()
                .forEach(id -> jdbc.queryForList("SELECT id FROM inventory_items WHERE id = ? FOR UPDATE",
                        Long.class, id));
    }

    /** Serializa las operaciones sobre una misma clave aunque la fila aún no exista. */
    private void lockKey(String service, Long referenceId) {
        jdbc.queryForList("SELECT pg_advisory_xact_lock(hashtextextended(?, 0))", service + ":" + referenceId);
    }

    private Long warehouseOf(ReservationRequest request) {
        if (request.branchId() != null) {
            Branch branch = branchRepository.findByIdAndDeletedAtIsNull(request.branchId())
                    .orElseThrow(() -> new DomainException("La sucursal de la caja no existe"));
            List<Warehouse> candidates = warehouseRepository
                    .findByCompanyIdAndBranchIdOrderByCodeAsc(branch.getCompanyId(), branch.getId()).stream()
                    .filter(warehouse -> !warehouse.isRetired())
                    .toList();
            if (candidates.size() == 1) {
                return candidates.get(0).getId();
            }
            List<Warehouse> mains = candidates.stream().filter(Warehouse::isMain).toList();
            if (mains.size() == 1) {
                return mains.get(0).getId();
            }
            throw new DomainException(candidates.isEmpty()
                    ? "La sucursal " + branch.getName() + " no tiene almacén asignado"
                    : "La sucursal " + branch.getName() + " tiene varios almacenes y ninguno es el principal");
        }
        List<Warehouse> mains = warehouseRepository.findAll().stream()
                .filter(warehouse -> warehouse.isMain() && !warehouse.isRetired())
                .toList();
        if (mains.size() != 1) {
            throw new DomainException("No hay un único almacén principal para reservar stock");
        }
        return mains.get(0).getId();
    }

    private static void requireKey(String service, Long referenceId) {
        if (!InventoryBookRefs.isSaleDocument(service) || referenceId == null) {
            throw new DomainException("La reserva exige un documento de venta válido");
        }
    }
}
