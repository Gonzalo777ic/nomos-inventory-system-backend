package com.valeerp.mrp;

import com.valeerp.catalog.model.ProductType;
import com.valeerp.catalog.model.Product;
import com.valeerp.integration.InventoryLookupPort;
import com.valeerp.catalog.repository.ProductRepository;
import com.valeerp.mrp.MrpFinishedProductDtos.FinishedProductListResponse;
import com.valeerp.mrp.MrpFinishedProductDtos.FinishedProductResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * Observa productos terminados (almacenables) y su receta MRP activa.
 */
@Service
public class MrpFinishedProductService {

    private final ProductRepository productRepository;
    private final BomRepository bomRepository;
    private final InventoryLookupPort inventory;

    public MrpFinishedProductService(ProductRepository productRepository,
                                     BomRepository bomRepository,
                                     InventoryLookupPort inventory) {
        this.productRepository = productRepository;
        this.bomRepository = bomRepository;
        this.inventory = inventory;
    }

    @Transactional(readOnly = true)
    public FinishedProductListResponse listFinished() {
        List<FinishedProductResponse> rows = new ArrayList<>();
        for (Product product : productRepository.findAll()) {
            if (product.isRetired()) {
                continue;
            }
            ProductType type = product.getProductType();
            if (type == ProductType.SERVICE) {
                continue;
            }
            List<BillOfMaterials> actives = bomRepository.findActiveByProductId(product.getId());
            BillOfMaterials active = actives.isEmpty() ? null : actives.get(0);
            int componentCount = 0;
            if (active != null) {
                BillOfMaterials withLines = bomRepository.findByIdWithLines(active.getId()).orElse(active);
                componentCount = withLines.getLines().size();
            }
            Integer onHand = inventory.onHand(product.getId());
            rows.add(new FinishedProductResponse(
                    product.getId(),
                    product.getSku(),
                    product.getName(),
                    type == null ? ProductType.STORABLE.name() : type.name(),
                    active != null,
                    active == null ? null : active.getId(),
                    active == null ? null : active.getCode(),
                    componentCount,
                    onHand == null ? 0 : onHand
            ));
        }
        return new FinishedProductListResponse(MrpPlanningPolicy.SALES_LOOKBACK_MONTHS, rows);
    }
}
