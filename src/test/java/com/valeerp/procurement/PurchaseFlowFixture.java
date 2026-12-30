package com.valeerp.procurement;

import com.valeerp.catalog.model.Brand;
import com.valeerp.catalog.model.Category;
import com.valeerp.catalog.model.CostingMethod;
import com.valeerp.catalog.model.Product;
import com.valeerp.catalog.model.UnitOfMeasure;
import com.valeerp.catalog.model.UomCategory;
import com.valeerp.catalog.repository.BrandRepository;
import com.valeerp.catalog.repository.CategoryRepository;
import com.valeerp.catalog.repository.ProductRepository;
import com.valeerp.catalog.repository.UnitOfMeasureRepository;
import com.valeerp.inventory.service.model.Warehouse;
import com.valeerp.inventory.service.repository.WarehouseRepository;
import com.valeerp.kernel.Money;
import com.valeerp.procurement.PurchaseOrderDtos.CreatePurchaseOrderRequest;
import com.valeerp.procurement.PurchaseOrderDtos.HeaderRequest;
import com.valeerp.procurement.PurchaseOrderDtos.LineRequest;
import com.valeerp.procurement.model.PurchaseOrderSubtype;
import com.valeerp.procurement.model.PurchaseOrderType;
import com.valeerp.procurement.model.PurchaseReceptionMethod;
import com.valeerp.procurement.model.Supplier;
import com.valeerp.procurement.repository.SupplierRepository;
import com.valeerp.support.IntegrationTestSupport;
import org.springframework.context.ApplicationContext;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Maestros mínimos para recorrer el flujo de compra. */
record PurchaseFlowFixture(String code, Long productId, Long supplierId, Long warehouseId, Long businessUnitId,
                           Long receiptConditionId, Long voucherTypeId, Long paymentTermId, Money unitCost) {

    static final int QUANTITY = 4;

    static PurchaseFlowFixture create(ApplicationContext context) {
        String code = "T" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
        long company = IntegrationTestSupport.COMPANY_ID;

        Long brand = context.getBean(BrandRepository.class)
                .save(Brand.register("Marca " + code, code, null, null)).getId();
        Long category = context.getBean(CategoryRepository.class)
                .save(Category.create("Categoría " + code, null, null)).getId();
        Long uom = context.getBean(UnitOfMeasureRepository.class)
                .save(UnitOfMeasure.define("Unidad " + code, code, UomCategory.UNIT)).getId();

        Money unitCost = aboveApprovalThreshold(context.getBean(PurchaseApprovalLevelRepository.class));
        Long product = context.getBean(ProductRepository.class).save(Product.register(code, "Producto " + code,
                brand, category, uom, null, unitCost, 0, CostingMethod.AVERAGE, unitCost)).getId();
        Long supplier = context.getBean(SupplierRepository.class).save(Supplier.registered("Proveedor " + code,
                code, "proveedor@valeerp.test", "999999999", "Av. Prueba 1", "Contacto")).getId();
        Long warehouse = context.getBean(WarehouseRepository.class).save(Warehouse.open(company, null, code,
                "Almacén " + code, "Av. Almacén 1", false)).getId();
        Long businessUnit = context.getBean(BusinessUnitRepository.class)
                .save(BusinessUnit.open(company, code, "Unidad " + code)).getId();
        Long condition = context.getBean(PurchaseReceiptConditionRepository.class)
                .save(PurchaseReceiptCondition.open(code, "Condición " + code)).getId();
        Long voucher = context.getBean(PurchaseVoucherTypeRepository.class)
                .save(PurchaseVoucherType.open(code, "Factura " + code)).getId();
        Long term = context.getBean(PurchasePaymentTermRepository.class)
                .save(PurchasePaymentTerm.open(code, "Crédito " + code)).getId();
        return new PurchaseFlowFixture(code, product, supplier, warehouse, businessUnit, condition, voucher, term,
                unitCost);
    }

    private static Money aboveApprovalThreshold(PurchaseApprovalLevelRepository levels) {
        List<PurchaseApprovalLevel> current = levels.findAll();
        if (current.isEmpty()) {
            current = List.of(levels.save(PurchaseApprovalLevel.create("Gerencia", Money.pen(1000),
                    PurchaseApproverRole.ROLE_ADMIN)));
        }
        Money highest = current.stream().map(PurchaseApprovalLevel::getThreshold)
                .reduce((a, b) -> a.isGreaterThan(b) ? a : b).orElseThrow();
        return highest.plus(Money.pen(100));
    }

    CreatePurchaseOrderRequest order() {
        LocalDate today = LocalDate.now();
        HeaderRequest header = new HeaderRequest(IntegrationTestSupport.COMPANY_ID, supplierId, today,
                today.plusDays(7), PurchaseOrderType.LOCAL.name(), PurchaseOrderSubtype.OC.name(), businessUnitId,
                warehouseId, PurchaseReceptionMethod.RECEIPT_TO_INVOICE.name(), receiptConditionId, voucherTypeId,
                paymentTermId, IntegrationTestSupport.TAX.id(), null, null, null, null, code, null, null, null, null);
        return new CreatePurchaseOrderRequest(header, List.of(new LineRequest(productId, QUANTITY, unitCost, 7, null)));
    }
}
