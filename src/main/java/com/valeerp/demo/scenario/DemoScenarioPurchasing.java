package com.valeerp.demo.scenario;

import com.valeerp.demo.scenario.DemoScenarioData.Item;
import com.valeerp.demo.scenario.DemoScenarioData.Vendor;
import com.valeerp.kernel.Currency;
import com.valeerp.kernel.DomainException;
import com.valeerp.procurement.BusinessUnit;
import com.valeerp.procurement.BusinessUnitService;
import com.valeerp.procurement.ProcurementProperties;
import com.valeerp.procurement.PurchaseCatalogService;
import com.valeerp.procurement.PurchaseOrderDtos.CreatePurchaseOrderRequest;
import com.valeerp.procurement.PurchaseOrderDtos.HeaderRequest;
import com.valeerp.procurement.PurchaseOrderDtos.LineRequest;
import com.valeerp.procurement.PurchaseOrderDtos.PurchaseOrderLineResponse;
import com.valeerp.procurement.PurchaseOrderDtos.PurchaseOrderResponse;
import com.valeerp.procurement.PurchaseOrderDtos.ReceiptLineRequest;
import com.valeerp.procurement.PurchaseOrderDtos.ReceivePurchaseOrderRequest;
import com.valeerp.procurement.PurchaseOrderService;
import com.valeerp.procurement.PurchasePaymentTerm;
import com.valeerp.procurement.PurchaseReceiptCondition;
import com.valeerp.procurement.PurchaseVoucherType;
import com.valeerp.procurement.SupplierDocumentPolicy;
import com.valeerp.procurement.SupplierRegistrationService;
import com.valeerp.procurement.TaxRateCatalogPort.TaxRateRef;
import com.valeerp.procurement.VendorBill;
import com.valeerp.procurement.VendorBillDtos;
import com.valeerp.procurement.VendorBillDtos.CreateVendorBillRequest;
import com.valeerp.procurement.VendorBillDtos.VendorBillResponse;
import com.valeerp.procurement.VendorBillRepository;
import com.valeerp.procurement.VendorBillService;
import com.valeerp.procurement.VendorBillStatus;
import com.valeerp.procurement.model.OrderStatus;
import com.valeerp.procurement.model.PurchaseOrder;
import com.valeerp.procurement.model.PurchaseOrderSubtype;
import com.valeerp.procurement.model.PurchaseOrderType;
import com.valeerp.procurement.model.PurchaseReceptionMethod;
import com.valeerp.procurement.model.Supplier;
import com.valeerp.procurement.repository.PurchaseOrderRepository;
import com.valeerp.procurement.repository.SupplierRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Proveedores, orden de compra, recepción y factura del escenario de demostración. */
@Component
@ConditionalOnProperty(name = DemoScenarioSeeder.ENABLED, havingValue = "true")
class DemoScenarioPurchasing {

    private final SupplierRegistrationService registration;
    private final SupplierRepository suppliers;
    private final BusinessUnitService businessUnits;
    private final PurchaseCatalogService catalog;
    private final PurchaseOrderService orders;
    private final PurchaseOrderRepository orderRepository;
    private final VendorBillService bills;
    private final VendorBillRepository billRepository;
    private final ProcurementProperties properties;
    private final Clock clock;

    DemoScenarioPurchasing(SupplierRegistrationService registration, SupplierRepository suppliers,
                           BusinessUnitService businessUnits, PurchaseCatalogService catalog,
                           PurchaseOrderService orders, PurchaseOrderRepository orderRepository,
                           VendorBillService bills, VendorBillRepository billRepository,
                           ProcurementProperties properties, Clock clock) {
        this.registration = registration;
        this.suppliers = suppliers;
        this.businessUnits = businessUnits;
        this.catalog = catalog;
        this.orders = orders;
        this.orderRepository = orderRepository;
        this.bills = bills;
        this.billRepository = billRepository;
        this.properties = properties;
        this.clock = clock;
    }

    boolean isComplete() {
        return billRepository.findByDocumentNumberOrderByIdAsc(DemoScenarioData.BILL_NUMBER).stream()
                .anyMatch(bill -> bill.getStatus() != VendorBillStatus.BORRADOR);
    }

    VendorBillResponse purchase(Long companyId, Long warehouseId, Map<String, Long> products, TaxRateRef tax) {
        Terms terms = terms(companyId, tax);
        Map<String, Long> vendors = new HashMap<>();
        for (Vendor vendor : DemoScenarioData.vendors()) {
            vendors.put(vendor.code(), supplier(vendor, terms));
        }
        LocalDate today = LocalDate.now(clock.withZone(ZoneId.systemDefault()));
        Long supplierId = vendors.get(DemoScenarioData.PRIMARY_VENDOR.code());

        List<PurchaseOrder> existing = orderRepository.findByReferenceOrderByIdAsc(DemoScenarioData.ORDER_REFERENCE);
        PurchaseOrderResponse order = existing.isEmpty()
                ? orders.create(orderRequest(companyId, supplierId, warehouseId, products, terms, today))
                : orders.get(existing.get(0).getId());
        order = advance(order, warehouseId, products, today);
        return bill(order, today);
    }

    private PurchaseOrderResponse advance(PurchaseOrderResponse order, Long warehouseId, Map<String, Long> products,
                                          LocalDate today) {
        Long id = order.id();
        if (status(order) == OrderStatus.BORRADOR) {
            order = orders.submit(id);
        }
        if (status(order) == OrderStatus.PENDIENTE_APROBACION) {
            order = orders.approve(id);
        }
        if (status(order) == OrderStatus.PENDIENTE) {
            order = orders.confirm(id);
        }
        if (status(order) == OrderStatus.CONFIRMADO || status(order) == OrderStatus.PARCIAL) {
            Map<Long, String> lots = new HashMap<>();
            DemoScenarioData.items().forEach(item -> lots.put(products.get(item.sku()), item.lot()));
            List<ReceiptLineRequest> lines = order.lines().stream()
                    .filter(line -> line.residualQuantity() > 0)
                    .map(line -> new ReceiptLineRequest(line.id(), line.residualQuantity(),
                            lots.get(line.productId()), null, null))
                    .toList();
            order = orders.receive(id, new ReceivePurchaseOrderRequest(warehouseId, lines, today, null,
                    DemoScenarioData.WAREHOUSE_NAME, DemoScenarioData.RECEIPT_DOCUMENT,
                    DemoScenarioData.RECEIPT_SERIES, DemoScenarioData.RECEIPT_NUMBER, DemoScenarioData.NOTES, null));
        }
        if (status(order) != OrderStatus.COMPLETO) {
            throw new DomainException("La orden " + DemoScenarioData.ORDER_REFERENCE + " está en estado "
                    + order.status());
        }
        return order;
    }

    private VendorBillResponse bill(PurchaseOrderResponse order, LocalDate today) {
        List<VendorBill> existing = billRepository.findByDocumentNumberOrderByIdAsc(DemoScenarioData.BILL_NUMBER);
        VendorBillResponse bill = existing.isEmpty()
                ? bills.create(new CreateVendorBillRequest(order.supplierId(), order.id(),
                DemoScenarioData.BILL_NUMBER, today, order.lines().stream().map(DemoScenarioPurchasing::billLine)
                .toList(), order.taxRateId(), null))
                : bills.get(existing.get(0).getId());
        if (VendorBillStatus.BORRADOR.name().equals(bill.status())) {
            return bills.post(bill.id());
        }
        return bill;
    }

    private static VendorBillDtos.LineRequest billLine(PurchaseOrderLineResponse line) {
        return new VendorBillDtos.LineRequest(line.productId(), line.productName(), line.quantity(), line.unitCost());
    }

    private CreatePurchaseOrderRequest orderRequest(Long companyId, Long supplierId, Long warehouseId,
                                                    Map<String, Long> products, Terms terms, LocalDate today) {
        int leadDays = properties.getDefaultLeadDays();
        HeaderRequest header = new HeaderRequest(companyId, supplierId, today, today.plusDays(leadDays),
                PurchaseOrderType.LOCAL.name(), PurchaseOrderSubtype.OC.name(), terms.businessUnitId(), warehouseId,
                PurchaseReceptionMethod.RECEIPT_TO_INVOICE.name(), terms.receiptConditionId(), terms.voucherTypeId(),
                terms.paymentTermId(), terms.taxRateId(), DemoScenarioData.PRIMARY_VENDOR.contact(),
                DemoScenarioData.PRIMARY_VENDOR.phone(), null, null, DemoScenarioData.ORDER_REFERENCE,
                null, null, null, DemoScenarioData.NOTES);
        List<LineRequest> lines = DemoScenarioData.items().stream()
                .map((Item item) -> new LineRequest(products.get(item.sku()), item.quantity(), item.cost(),
                        leadDays, null))
                .toList();
        return new CreatePurchaseOrderRequest(header, lines);
    }

    private Long supplier(Vendor vendor, Terms terms) {
        return suppliers.findByTaxId(vendor.taxId()).map(Supplier::getId).orElseGet(() -> {
            Supplier supplier = Supplier.registered(vendor.name(), vendor.taxId(), vendor.email(), vendor.phone(),
                    vendor.address(), vendor.contact());
            supplier.identify(SupplierDocumentPolicy.COUNTRY,
                    SupplierDocumentPolicy.rucKind(vendor.taxId()).orElse(null), vendor.code());
            supplier.assignPurchaseDefaults(Currency.PEN.code(), terms.voucherTypeId(), terms.paymentTermId(),
                    terms.taxRateId());
            return registration.register(supplier).getId();
        });
    }

    private Terms terms(Long companyId, TaxRateRef tax) {
        Long unit = businessUnits.list(companyId).stream()
                .filter(found -> DemoScenarioData.BUSINESS_UNIT_CODE.equals(found.getCode()))
                .map(BusinessUnit::getId).findAny()
                .orElseGet(() -> businessUnits.open(companyId, DemoScenarioData.BUSINESS_UNIT_CODE,
                        DemoScenarioData.BUSINESS_UNIT_NAME).getId());
        String voucherCode = properties.getDefaultVoucherCode();
        Long voucher = catalog.voucherTypes().stream().filter(found -> voucherCode.equals(found.getCode()))
                .map(PurchaseVoucherType::getId).findAny()
                .orElseGet(() -> catalog.openVoucher(voucherCode, DemoScenarioData.VOUCHER_NAME).getId());
        String termCode = properties.getDefaultPaymentTermCode();
        Long term = catalog.paymentTerms().stream().filter(found -> termCode.equals(found.getCode()))
                .map(PurchasePaymentTerm::getId).findAny()
                .orElseGet(() -> catalog.openTerm(termCode, DemoScenarioData.PAYMENT_TERM_NAME).getId());
        Long condition = catalog.receiptConditions().stream()
                .filter(found -> DemoScenarioData.RECEIPT_CONDITION_CODE.equals(found.getCode()))
                .map(PurchaseReceiptCondition::getId).findAny()
                .orElseGet(() -> catalog.openReceiptCondition(DemoScenarioData.RECEIPT_CONDITION_CODE,
                        DemoScenarioData.RECEIPT_CONDITION_NAME).getId());
        return new Terms(unit, voucher, term, condition, tax.id());
    }

    private static OrderStatus status(PurchaseOrderResponse order) {
        return OrderStatus.valueOf(order.status());
    }

    private record Terms(Long businessUnitId, Long voucherTypeId, Long paymentTermId, Long receiptConditionId,
                         Long taxRateId) {
    }
}
