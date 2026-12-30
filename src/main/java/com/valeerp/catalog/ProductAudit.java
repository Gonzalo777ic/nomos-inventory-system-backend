package com.valeerp.catalog;

import com.valeerp.audit.AuditAction;
import com.valeerp.audit.AuditEntityType;
import com.valeerp.audit.AuditHistoryService;
import com.valeerp.audit.AuditSnapshot;
import com.valeerp.catalog.model.Product;
import com.valeerp.catalog.pricing.PriceActor;
import com.valeerp.catalog.pricing.PriceHistoryEntry;
import com.valeerp.catalog.pricing.PriceHistoryRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

/** Registra los cambios de un producto en el historial de auditoría. */
@Component
public class ProductAudit {

    private final AuditHistoryService audit;
    private final PriceHistoryRepository priceHistory;
    private final Clock clock;

    public ProductAudit(AuditHistoryService audit, PriceHistoryRepository priceHistory, Clock clock) {
        this.audit = audit;
        this.priceHistory = priceHistory;
        this.clock = clock;
    }

    public static AuditSnapshot snapshot(Product product) {
        return AuditSnapshot.empty()
                .put("sku", product.getSku())
                .put("name", product.getName())
                .put("productType", product.getProductType())
                .put("brandId", product.getBrandId())
                .put("categoryId", product.getCategoryId())
                .put("unitOfMeasureId", product.getUnitOfMeasureId())
                .put("barcode", product.getBarcode())
                .put("listPrice", product.getListPrice())
                .put("minStockThreshold", product.getMinStockThreshold())
                .put("costingMethod", product.getCostingMethod())
                .put("standardCost", product.getStandardCost())
                .retirement(product);
    }

    @Transactional
    public void created(Product product) {
        audit.record(AuditEntityType.PRODUCT, product, AuditAction.CREATE, AuditSnapshot.empty(), snapshot(product));
    }

    @Transactional
    public void updated(Product product, AuditSnapshot before) {
        audit.record(AuditEntityType.PRODUCT, product, AuditAction.UPDATE, before, snapshot(product));
    }

    @Transactional
    public void retired(Product product, AuditSnapshot before) {
        audit.record(AuditEntityType.PRODUCT, product, AuditAction.RETIRE, before, snapshot(product));
        priceHistory.save(PriceHistoryEntry.retirement(product.getId(), product.getListPrice(),
                PriceActor.current(), clock.instant()));
    }
}
