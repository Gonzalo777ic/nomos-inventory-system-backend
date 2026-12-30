package com.valeerp.inventory.transfer;

import com.valeerp.inventory.OperationType;
import com.valeerp.inventory.StockReservationService;
import com.valeerp.inventory.StockService;
import com.valeerp.inventory.location.InternalLocationRepository;
import com.valeerp.inventory.location.InternalLocationService;
import com.valeerp.inventory.location.InternalLocationType;
import com.valeerp.inventory.service.model.InventoryBookRefs;
import com.valeerp.inventory.service.model.InventoryItem;
import com.valeerp.inventory.service.model.InventoryMovement;
import com.valeerp.catalog.repository.ProductRepository;
import com.valeerp.inventory.service.repository.WarehouseRepository;
import com.valeerp.inventory.stock.FefoAllocationService;
import com.valeerp.inventory.stock.FefoPolicy.Allocation;
import com.valeerp.inventory.transfer.WarehouseTransferDtos.CreateRequest;
import com.valeerp.inventory.transfer.WarehouseTransferDtos.LineRequest;
import com.valeerp.inventory.transfer.WarehouseTransferDtos.Response;
import com.valeerp.kernel.Actors;
import com.valeerp.kernel.DomainException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Service
public class WarehouseTransferService {

    private final WarehouseTransferRepository transferRepository;
    private final WarehouseRepository warehouseRepository;
    private final ProductRepository productRepository;
    private final InternalLocationService locationService;
    private final InternalLocationRepository locationRepository;
    private final StockService stockService;
    private final StockReservationService reservationService;
    private final FefoAllocationService fefo;
    private final Clock clock;

    public WarehouseTransferService(WarehouseTransferRepository transferRepository,
                                    WarehouseRepository warehouseRepository,
                                    ProductRepository productRepository,
                                    InternalLocationService locationService,
                                    InternalLocationRepository locationRepository,
                                    StockService stockService,
                                    StockReservationService reservationService,
                                    FefoAllocationService fefo,
                                    Clock clock) {
        this.transferRepository = transferRepository;
        this.warehouseRepository = warehouseRepository;
        this.productRepository = productRepository;
        this.locationService = locationService;
        this.locationRepository = locationRepository;
        this.stockService = stockService;
        this.reservationService = reservationService;
        this.fefo = fefo;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<Response> list() {
        return transferRepository.findAllByOrderByIdDesc().stream().map(Response::from).toList();
    }

    @Transactional(readOnly = true)
    public Response get(Long id) {
        return Response.from(require(id));
    }

    @Transactional
    public Response create(CreateRequest request) {
        if (!warehouseRepository.existsById(request.sourceWarehouseId())
                || !warehouseRepository.existsById(request.destinationWarehouseId())) {
            throw new DomainException("El almacén no existe");
        }
        String code = request.code().trim().toUpperCase();
        if (transferRepository.existsByCode(code)) {
            throw new DomainException("Ya existe una transferencia con código " + code);
        }
        WarehouseTransfer transfer = WarehouseTransfer.draft(code, request.sourceWarehouseId(),
                request.destinationWarehouseId(), request.notes(), Actors.current(), Instant.now(clock));
        for (LineRequest line : request.lines()) {
            if (!productRepository.existsById(line.productId())) {
                throw new DomainException("El producto no existe");
            }
            checkLocation(request.sourceWarehouseId(), line.sourceLocationId());
            checkLocation(request.destinationWarehouseId(), line.destinationLocationId());
            if (line.sourceQuantId() != null) {
                namedQuant(request.sourceWarehouseId(), line.productId(), line.sourceQuantId());
            }
            transfer.addLine(line.productId(), line.quantity(), line.sourceQuantId(), line.sourceLocationId(),
                    line.destinationLocationId());
        }
        return Response.from(transferRepository.save(transfer));
    }

    /** Saca la mercadería del origen; queda en tránsito hasta la recepción. */
    @Transactional
    public Response send(Long id) {
        WarehouseTransfer transfer = require(id);
        if (transfer.getStatus() != WarehouseTransferStatus.DRAFT) {
            throw new DomainException("Solo se envía una transferencia en borrador");
        }
        String reason = "Transferencia " + transfer.getCode() + " (envío)";
        for (WarehouseTransferLine line : List.copyOf(transfer.getLines())) {
            List<Allocation> allocations = line.getSourceQuantId() != null
                    ? List.of(new Allocation(namedQuant(transfer.getSourceWarehouseId(), line.getProductId(),
                    line.getSourceQuantId()), line.getQuantity()))
                    : fefo.allocate(line.getProductId(), transfer.getSourceWarehouseId(), line.getSourceLocationId(),
                    line.getQuantity(), OperationType.INTERNAL_TRANSFER, Map.of());
            boolean first = true;
            for (Allocation allocation : allocations) {
                InventoryItem quant = allocation.quant();
                InventoryMovement out = stockService.adjustLot(quant.getId(), -allocation.quantity(),
                        OperationType.INTERNAL_TRANSFER, reason, transfer.getId(),
                        InventoryBookRefs.WAREHOUSE_TRANSFER);
                WarehouseTransferLine target = first ? line
                        : transfer.addLine(line.getProductId(), allocation.quantity(), quant.getId(),
                        quant.getInternalLocationId(), line.getDestinationLocationId());
                target.dispatch(quant, allocation.quantity(), out.getUnitCost());
                first = false;
            }
        }
        transfer.send(Instant.now(clock));
        return Response.from(transferRepository.saveAndFlush(transfer));
    }

    @Transactional
    public Response markInTransit(Long id, String carrierReference) {
        WarehouseTransfer transfer = require(id);
        transfer.markInTransit(carrierReference, Instant.now(clock));
        return Response.from(transferRepository.save(transfer));
    }

    @Transactional
    public Response receive(Long id, Long destinationLocationId) {
        WarehouseTransfer transfer = require(id);
        checkLocation(transfer.getDestinationWarehouseId(), destinationLocationId);
        transfer.receive(Instant.now(clock));
        String reason = "Transferencia " + transfer.getCode() + " (recepción)";
        for (WarehouseTransferLine line : transfer.getLines()) {
            Long location = destinationLocationId != null ? destinationLocationId
                    : line.getDestinationLocationId() != null ? line.getDestinationLocationId()
                    : locationRepository.defaultLocationId(transfer.getDestinationWarehouseId(),
                    InternalLocationType.STOCK);
            stockService.receive(line.getProductId(), transfer.getDestinationWarehouseId(), location,
                    line.getLotNumber(), line.getSerialNumber(), line.getQuantity(), line.getUnitCost(),
                    OperationType.INTERNAL_TRANSFER, transfer.getId(), InventoryBookRefs.WAREHOUSE_TRANSFER,
                    reason, line.getExpirationDate());
            line.receiveInto(location);
        }
        return Response.from(transferRepository.save(transfer));
    }

    /** Anular una transferencia ya enviada devuelve la mercadería a su lote de origen. */
    @Transactional
    public Response cancel(Long id) {
        WarehouseTransfer transfer = require(id);
        boolean restore = transfer.holdsTransitStock();
        transfer.cancel(Instant.now(clock));
        if (restore) {
            stockService.reverseReference(transfer.getId(), InventoryBookRefs.WAREHOUSE_TRANSFER,
                    "Anulación de transferencia " + transfer.getCode());
        }
        return Response.from(transferRepository.save(transfer));
    }

    private InventoryItem namedQuant(Long warehouseId, Long productId, Long quantId) {
        return reservationService.resolveNamedQuant(productId, warehouseId, null, quantId, null, null);
    }

    private void checkLocation(Long warehouseId, Long locationId) {
        if (locationId != null) {
            locationService.requireOwned(warehouseId, locationId);
        }
    }

    private WarehouseTransfer require(Long id) {
        return transferRepository.findById(id)
                .orElseThrow(() -> new DomainException("La transferencia no existe"));
    }
}
