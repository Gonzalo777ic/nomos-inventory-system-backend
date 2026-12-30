package com.valeerp.procurement;

import com.valeerp.integration.PurchaseLedgerPort;
import com.valeerp.integration.PurchaseLedgerPort.LotRef;
import com.valeerp.procurement.model.OrderStatus;
import com.valeerp.procurement.model.PurchaseOrder;
import com.valeerp.procurement.repository.PurchaseOrderRepository;
import com.valeerp.kernel.DomainException;
import com.valeerp.procurement.VendorReturnDtos.CreateRequest;
import com.valeerp.procurement.VendorReturnDtos.LineRequest;
import com.valeerp.procurement.VendorReturnDtos.LineResponse;
import com.valeerp.procurement.VendorReturnDtos.Response;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
public class VendorReturnService {

    private final VendorReturnRepository vendorReturnRepository;
    private final PurchaseOrderRepository purchaseOrderRepository;
    private final PurchaseLedgerPort ledger;
    private final GoodsReturnedPort goodsReturnedPort;
    private final Clock clock;

    public VendorReturnService(VendorReturnRepository vendorReturnRepository,
                               PurchaseOrderRepository purchaseOrderRepository,
                               PurchaseLedgerPort ledger,
                               GoodsReturnedPort goodsReturnedPort,
                               Clock clock) {
        this.vendorReturnRepository = vendorReturnRepository;
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.ledger = ledger;
        this.goodsReturnedPort = goodsReturnedPort;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<Response> listAll() {
        return vendorReturnRepository.findAllWithLines().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Response> listByPurchaseOrder(Long purchaseOrderId) {
        return vendorReturnRepository.findByPurchaseOrderIdOrderByReturnDateDesc(purchaseOrderId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public Response get(Long id) {
        return toResponse(requireWithLines(id));
    }

    @Transactional
    public Response createDraft(CreateRequest request) {
        PurchaseOrder order = purchaseOrderRepository.findByIdWithDetailsAndSupplier(request.purchaseOrderId())
                .orElseThrow(() -> new DomainException("Orden de compra no encontrada"));
        if (order.getStatus() != OrderStatus.COMPLETO
                && order.getStatus() != OrderStatus.CONFIRMADO
                && order.getStatus() != OrderStatus.PARCIAL) {
            throw new DomainException("Solo se devolución sobre una OC confirmada, parcial o completa");
        }
        LocalDate returnDate = request.returnDate() == null ? LocalDate.now(clock) : request.returnDate();
        VendorReturn document = VendorReturn.draft(
                order.getId(),
                order.getSupplier().getId(),
                returnDate,
                request.reason()
        );
        for (LineRequest line : request.lines()) {
            LotRef lot = ledger.lot(line.lotId(), line.productId());
            if (lot.quantity() < line.quantity()) {
                throw new DomainException("Stock insuficiente en el lote " + lot.lotNumber());
            }
            document.addLine(line.productId(), line.lotId(), line.quantity(), line.unitCost());
        }
        return toResponse(vendorReturnRepository.save(document));
    }

    @Transactional
    public Response confirm(Long id) {
        VendorReturn document = requireWithLines(id);
        document.confirm();
        Instant occurredAt = Instant.now(clock);
        Long warehouseId = null;
        List<GoodsReturned.Line> eventLines = new ArrayList<>();
        for (VendorReturnLine line : document.getLines()) {
            LotRef lot = ledger.lot(line.getLotId(), line.getProductId());
            warehouseId = lot.warehouseId();
            ledger.adjustForVendorReturn(lot.id(), -line.getQuantity(),
                    "Devolución a proveedor " + document.getId(), document.getId());
            eventLines.add(new GoodsReturned.Line(
                    line.getProductId(),
                    line.getLotId(),
                    line.getQuantity(),
                    line.getUnitCost()));
        }
        goodsReturnedPort.publish(new GoodsReturned(
                document.getId(),
                document.getPurchaseOrderId(),
                warehouseId,
                occurredAt,
                eventLines));
        return toResponse(vendorReturnRepository.save(document));
    }

    @Transactional
    public Response cancel(Long id) {
        VendorReturn document = requireWithLines(id);
        boolean wasConfirmed = document.isConfirmed();
        document.cancel();
        if (wasConfirmed) {
            for (VendorReturnLine line : document.getLines()) {
                ledger.adjustForVendorReturn(line.getLotId(), line.getQuantity(),
                        "Reverso devolución proveedor " + document.getId(), document.getId());
            }
        }
        return toResponse(vendorReturnRepository.save(document));
    }

    private VendorReturn requireWithLines(Long id) {
        return vendorReturnRepository.findByIdWithLines(id)
                .orElseThrow(() -> new DomainException("Devolución a proveedor no encontrada"));
    }

    private Response toResponse(VendorReturn document) {
        List<LineResponse> lines = document.getLines().stream()
                .map(line -> new LineResponse(
                        line.getId(),
                        line.getProductId(),
                        line.getLotId(),
                        line.getQuantity(),
                        line.getUnitCost()
                ))
                .toList();
        return new Response(
                document.getId(),
                document.getPurchaseOrderId(),
                document.getSupplierId(),
                document.getReturnDate(),
                document.getStatus(),
                document.getTotalAmount(),
                document.getReason(),
                lines
        );
    }
}
