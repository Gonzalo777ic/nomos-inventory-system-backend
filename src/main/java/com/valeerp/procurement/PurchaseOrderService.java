package com.valeerp.procurement;

import com.valeerp.procurement.model.OrderStatus;
import com.valeerp.procurement.model.PurchaseOrderSubtype;
import com.valeerp.procurement.model.PurchaseOrderType;
import com.valeerp.procurement.model.PurchaseReceptionMethod;
import com.valeerp.catalog.model.Product;
import com.valeerp.procurement.model.PurchaseOrder;
import com.valeerp.procurement.model.PurchaseOrderDetail;
import com.valeerp.procurement.model.Supplier;
import com.valeerp.integration.InventoryLookupPort;
import com.valeerp.integration.InventoryLookupPort.WarehouseRef;
import com.valeerp.integration.PurchaseLedgerPort;
import com.valeerp.catalog.repository.ProductRepository;
import com.valeerp.procurement.repository.PurchaseOrderRepository;
import com.valeerp.procurement.repository.SupplierRepository;
import com.valeerp.kernel.DomainException;
import com.valeerp.procurement.PurchaseOrderDtos.CreatePurchaseOrderRequest;
import com.valeerp.procurement.PurchaseOrderDtos.HeaderRequest;
import com.valeerp.procurement.PurchaseOrderDtos.LineRequest;
import com.valeerp.procurement.PurchaseOrderDtos.PurchaseOrderLineResponse;
import com.valeerp.procurement.PurchaseOrderDtos.PurchaseOrderResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
public class PurchaseOrderService {

    private final PurchaseOrderRepository purchaseOrderRepository;
    private final SupplierRepository supplierRepository;
    private final ProductRepository productRepository;
    private final InventoryLookupPort warehouses;
    private final PurchaseApprovalService approvalService;
    private final Clock clock;
    private final PurchaseReceiptService purchaseReceiptService;
    private final BusinessUnitService businessUnitService;
    private final PurchaseCatalogService purchaseCatalogService;
    private final PurchaseLedgerPort ledger;
    private final VendorBillRepository vendorBillRepository;

    public PurchaseOrderService(
            PurchaseOrderRepository purchaseOrderRepository,
            SupplierRepository supplierRepository,
            ProductRepository productRepository,
            InventoryLookupPort warehouses,
            PurchaseApprovalService approvalService,
            Clock clock,
            PurchaseReceiptService purchaseReceiptService,
            BusinessUnitService businessUnitService,
            PurchaseCatalogService purchaseCatalogService,
            PurchaseLedgerPort ledger,
            VendorBillRepository vendorBillRepository
    ) {
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.supplierRepository = supplierRepository;
        this.productRepository = productRepository;
        this.warehouses = warehouses;
        this.approvalService = approvalService;
        this.clock = clock;
        this.purchaseReceiptService = purchaseReceiptService;
        this.businessUnitService = businessUnitService;
        this.purchaseCatalogService = purchaseCatalogService;
        this.ledger = ledger;
        this.vendorBillRepository = vendorBillRepository;
    }

    @Transactional(readOnly = true)
    public PurchaseOrderResponse get(Long id) { return toResponse(requireOrder(id)); }

    @Transactional(readOnly = true)
    public List<PurchaseOrderResponse> list() {
        return purchaseOrderRepository.findAllWithSupplierAndDetailsAndProducts().stream().map(this::toResponse).toList();
    }

    @Transactional
    public PurchaseOrderResponse create(CreatePurchaseOrderRequest request) {
        HeaderRequest header = request.header();
        Supplier supplier = requireSupplier(header.supplierId());
        PurchaseOrder order = PurchaseOrder.draft(supplier, header.orderDate(), header.deliveryDate());
        applyHeader(order, supplier, header);
        order.replaceDetails(lines(order, request.lines(), header.orderDate()));
        return toResponse(purchaseOrderRepository.save(order));
    }

    @Transactional
    public PurchaseOrderResponse update(Long id, CreatePurchaseOrderRequest request) {
        PurchaseOrder order = requireOrder(id);
        HeaderRequest header = request.header();
        Supplier supplier = requireSupplier(header.supplierId());
        order.reschedule(supplier, header.orderDate(), header.deliveryDate());
        applyHeader(order, supplier, header);
        order.replaceDetails(lines(order, request.lines(), header.orderDate()));
        return toResponse(purchaseOrderRepository.save(order));
    }

    @Transactional public PurchaseOrderResponse submit(Long id) { PurchaseOrder order = requireOrder(id); approvalService.submit(order); return toResponse(purchaseOrderRepository.save(order)); }
    @Transactional public PurchaseOrderResponse approve(Long id) { PurchaseOrder order = requireOrder(id); approvalService.decide(order, PurchaseApprovalDecision.Outcome.APPROVED); return toResponse(purchaseOrderRepository.save(order)); }
    @Transactional public PurchaseOrderResponse rejectApproval(Long id) { PurchaseOrder order = requireOrder(id); approvalService.decide(order, PurchaseApprovalDecision.Outcome.REJECTED); return toResponse(purchaseOrderRepository.save(order)); }

    @Transactional
    public PurchaseOrderResponse duplicate(Long id) {
        return copyAsDraft(requireOrder(id));
    }

    @Transactional
    public PurchaseOrderResponse repeatLastPurchase(Long supplierId) {
        requireSupplier(supplierId);
        PurchaseOrder last = purchaseOrderRepository.findBySupplierId(supplierId).stream()
                .filter(order -> ProcurementScopes.isCommitted(order.getStatus()))
                .max(Comparator.comparing(PurchaseOrder::getOrderDate).thenComparing(PurchaseOrder::getId))
                .orElseThrow(() -> new DomainException("El proveedor no tiene compras anteriores"));
        return copyAsDraft(last);
    }

    private PurchaseOrderResponse copyAsDraft(PurchaseOrder source) {
        // Misma zona que usa @PastOrPresent sobre orderDate.
        LocalDate today = LocalDate.now(clock.withZone(ZoneId.systemDefault()));
        long leadDays = Math.max(0, ChronoUnit.DAYS.between(source.getOrderDate(), source.getDeliveryDate()));
        Supplier supplier = requireSupplier(source.getSupplier().getId());
        PurchaseOrder copy = PurchaseOrder.draft(supplier, today, today.plusDays(leadDays));
        copy.describeHeader(source.getLegalEntityId(), source.getOrderType(), source.getOrderSubtype(),
                source.getBusinessUnitId(), source.getReceiptWarehouseId(), source.getReceptionMethod(),
                source.getReceiptConditionId(), source.getVoucherTypeId(), source.getPaymentTermId(),
                source.getTaxRateId(), source.getContact(), source.getPhone(), source.getDeliveryTimeLabel(),
                source.getLanguage(), null, source.getEconomicConditions(), source.getSupplierAddress(),
                source.getReceiptAddress(), source.getObservations());
        List<PurchaseOrderDetail> details = new ArrayList<>();
        for (PurchaseOrderDetail line : source.activeDetails()) {
            LocalDate promised = null;
            if (line.getLeadTimeDays() != null) {
                promised = today.plusDays(line.getLeadTimeDays());
            } else if (line.getPromisedDeliveryDate() != null) {
                long offset = ChronoUnit.DAYS.between(source.getOrderDate(), line.getPromisedDeliveryDate());
                promised = today.plusDays(Math.max(0, offset));
            }
            PurchaseOrderDetail detail = PurchaseOrderDetail.line(copy, line.getProduct(), line.getQuantity(),
                    line.getUnitCost(), line.getLeadTimeDays(), promised);
            details.add(detail);
        }
        copy.replaceDetails(details);
        return toResponse(purchaseOrderRepository.save(copy));
    }
    /** Confirma una orden aprobada para habilitar su recepción. */
    @Transactional
    public PurchaseOrderResponse confirm(Long id) {
        PurchaseOrder order = requireOrder(id);
        if (order.getStatus() != OrderStatus.PENDIENTE) {
            throw new DomainException("Solo se confirma una orden pendiente");
        }
        order.requestTransition(OrderStatus.CONFIRMADO, false);
        return toResponse(purchaseOrderRepository.save(order));
    }

    @Transactional public PurchaseOrderResponse cancel(Long id) { PurchaseOrder order = requireOrder(id); order.cancelOpen(); return toResponse(purchaseOrderRepository.save(order)); }
    @Transactional public PurchaseOrderResponse receive(Long id, PurchaseOrderDtos.ReceivePurchaseOrderRequest request) { return toResponse(purchaseReceiptService.receive(id, request)); }
    @Transactional
    public PurchaseOrderResponse reopenDraft(Long id) {
        PurchaseOrder order = requireOrder(id);
        if (ledger.hasReceipts(id)) {
            throw new DomainException("No se puede volver a borrador: la orden ya generó stock");
        }
        if (!vendorBillRepository.findByPurchaseOrderId(id).isEmpty()) {
            throw new DomainException("No se puede volver a borrador: la orden ya tiene factura vinculada");
        }
        order.reopenDraft();
        return toResponse(purchaseOrderRepository.save(order));
    }

    private void applyHeader(PurchaseOrder order, Supplier supplier, HeaderRequest header) {
        businessUnitService.require(header.businessUnitId());
        purchaseCatalogService.requirePaymentTerm(header.paymentTermId());
        purchaseCatalogService.requireVoucher(header.voucherTypeId());
        purchaseCatalogService.requireReceiptCondition(header.receiptConditionId());
        WarehouseRef warehouse = warehouses.warehouse(header.receiptWarehouseId())
                .orElseThrow(() -> new DomainException("Almacén de recepción no encontrado"));
        if (!warehouse.companyId().equals(header.legalEntityId())) {
            throw new DomainException("El almacén de recepción no pertenece a la empresa");
        }
        order.describeHeader(
                header.legalEntityId(),
                PurchaseOrderType.require(header.orderType()),
                PurchaseOrderSubtype.OC,
                header.businessUnitId(),
                header.receiptWarehouseId(),
                PurchaseReceptionMethod.require(header.receptionMethod()),
                header.receiptConditionId(),
                header.voucherTypeId(),
                header.paymentTermId(),
                header.taxRateId(),
                header.contact(),
                header.phone(),
                header.deliveryTimeLabel(),
                header.language(),
                header.reference(),
                header.economicConditions(),
                header.supplierAddress() == null || header.supplierAddress().isBlank() ? supplier.getAddress() : header.supplierAddress(),
                header.receiptAddress() == null || header.receiptAddress().isBlank() ? warehouse.locationAddress() : header.receiptAddress(),
                header.observations()
        );
    }

    private List<PurchaseOrderDetail> lines(PurchaseOrder order, List<LineRequest> requests, java.time.LocalDate orderDate) {
        List<PurchaseOrderDetail> details = new ArrayList<>();
        for (LineRequest line : requests) {
            Product product = productRepository.findById(line.productId()).orElseThrow(() -> new DomainException("Producto no existe: " + line.productId()));
            PurchaseOrderDetail detail = PurchaseOrderDetail.line(order, product, line.quantity(), line.unitCost(),
                    line.leadTimeDays(), line.promisedDeliveryDate() != null ? line.promisedDeliveryDate() : (line.leadTimeDays() == null ? null : orderDate.plusDays(line.leadTimeDays())));
            details.add(detail);
        }
        return details;
    }

    private Supplier requireSupplier(Long id) { return supplierRepository.findById(id).orElseThrow(() -> new DomainException("Proveedor no existe")); }

    private PurchaseOrder requireOrder(Long id) {
        return purchaseOrderRepository.findByIdWithDetailsAndSupplier(id).orElseThrow(() -> new DomainException("Orden de compra no encontrada"));
    }

    private PurchaseOrderResponse toResponse(PurchaseOrder order) {
        List<PurchaseOrderLineResponse> lines = new ArrayList<>();
        for (PurchaseOrderDetail detail : order.activeDetails()) {
            lines.add(new PurchaseOrderLineResponse(
                    detail.getId(),
                    detail.getProduct() == null ? null : detail.getProduct().getId(),
                    detail.getProduct() == null ? null : detail.getProduct().getName(),
                    detail.getQuantity(),
                    detail.getReceivedQuantity(),
                    detail.residualQuantity(),
                    detail.getUnitCost(),
                    detail.getLeadTimeDays(),
                    detail.getPromisedDeliveryDate()));
        }
        return new PurchaseOrderResponse(
                order.getId(),
                order.getLegalEntityId(),
                order.getSupplier() == null ? null : order.getSupplier().getId(),
                order.getSupplier() == null ? null : order.getSupplier().getName(),
                order.getOrderDate(),
                order.getDeliveryDate(),
                order.getOrderType() == null ? null : order.getOrderType().name(),
                order.getOrderSubtype() == null ? null : order.getOrderSubtype().name(),
                order.getBusinessUnitId(),
                order.getReceiptWarehouseId(),
                order.getReceptionMethod() == null ? null : order.getReceptionMethod().name(),
                order.getReceiptConditionId(),
                order.getVoucherTypeId(),
                order.getPaymentTermId(),
                order.getTaxRateId(),
                order.getContact(),
                order.getPhone(),
                order.getDeliveryTimeLabel(),
                order.getLanguage(),
                order.getReference(),
                order.getEconomicConditions(),
                order.getSupplierAddress(),
                order.getReceiptAddress(),
                order.getObservations(),
                order.getTotalAmount(),
                order.getStatus() == null ? null : order.getStatus().name(),
                order.totalResidualQuantity(),
                lines);
    }
}
