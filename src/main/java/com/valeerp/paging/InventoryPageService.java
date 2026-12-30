package com.valeerp.paging;

import com.valeerp.catalog.CatalogProductDtos.ProductResponse;
import com.valeerp.catalog.CatalogProductService;
import com.valeerp.catalog.model.ProductType;
import com.valeerp.inventory.MovementQueryService;
import com.valeerp.inventory.OperationType;
import com.valeerp.inventory.StockDtos.MovementResponse;
import com.valeerp.inventory.service.model.InventoryMovement;
import com.valeerp.catalog.model.Product;
import com.valeerp.procurement.model.Supplier;
import com.valeerp.inventory.service.repository.InventoryMovementRepository;
import com.valeerp.catalog.repository.ProductRepository;
import com.valeerp.procurement.repository.SupplierRepository;
import com.valeerp.kernel.paging.Filters;
import com.valeerp.kernel.paging.PageQuery;
import com.valeerp.kernel.paging.PageResponse;
import com.valeerp.procurement.model.SupplierStanding;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Map;
import java.util.function.Function;

@Service
@Transactional(readOnly = true)
public class InventoryPageService {

    private static final Map<String, String> PRODUCT_SORT = Map.of(
            "id", "id", "sku", "sku", "name", "name", "barcode", "barcode", "productType", "productType",
            "listPrice", "listPrice.amount", "price", "listPrice.amount", "minStockThreshold", "minStockThreshold",
            "createdAt", "createdAt", "updatedAt", "updatedAt");
    private static final Map<String, String> SUPPLIER_SORT = Map.of(
            "id", "id", "name", "name", "taxId", "taxId", "email", "email", "standing", "standing",
            "countryCode", "countryCode", "createdAt", "createdAt", "updatedAt", "updatedAt");
    private static final Map<String, String> MOVEMENT_SORT = Map.of(
            "id", "id", "movementDate", "movementDate", "quantityChange", "quantityChange",
            "operationType", "operationType", "type", "operationType", "lotNumber", "lotNumber",
            "warehouseId", "warehouseId", "productId", "product.id");

    private final ProductRepository products;
    private final SupplierRepository suppliers;
    private final InventoryMovementRepository movements;
    private final CatalogProductService catalog;
    private final MovementQueryService movementQuery;
    private final PageQuery pageQuery;

    public InventoryPageService(ProductRepository products, SupplierRepository suppliers,
                                InventoryMovementRepository movements, CatalogProductService catalog,
                                MovementQueryService movementQuery, PageQuery pageQuery) {
        this.products = products;
        this.suppliers = suppliers;
        this.movements = movements;
        this.catalog = catalog;
        this.movementQuery = movementQuery;
        this.pageQuery = pageQuery;
    }

    public PageResponse<ProductResponse> products(Paging paging, Long categoryId, Long brandId,
                                                  Long unitOfMeasureId, ProductType type) {
        Pageable page = paging.toPageable(pageQuery, PRODUCT_SORT, Sort.by("name"));
        Page<Product> found = products.findAll((root, query, cb) -> new Filters<Product>(root, cb)
                .search(paging.q(), "sku", "name", "barcode")
                .equal("categoryId", categoryId)
                .equal("brandId", brandId)
                .equal("unitOfMeasureId", unitOfMeasureId)
                .equal("productType", type)
                .build(), page);
        Map<Long, ProductResponse> responses = catalog.toResponses(found.getContent());
        return PageResponse.of(found, product -> responses.get(product.getId()));
    }

    public PageResponse<Supplier> suppliers(Paging paging, SupplierStanding standing, String countryCode) {
        Pageable page = paging.toPageable(pageQuery, SUPPLIER_SORT, Sort.by("name"));
        return PageResponse.of(suppliers.findAll((root, query, cb) -> new Filters<Supplier>(root, cb)
                .search(paging.q(), "name", "taxId", "email", "contactName", "phone")
                .equal("standing", standing)
                .equal("countryCode", countryCode == null || countryCode.isBlank() ? null : countryCode.trim())
                .build(), page), Function.identity());
    }

    public PageResponse<MovementResponse> movements(Paging paging, MovementFilter filter) {
        Pageable page = paging.toPageable(pageQuery, MOVEMENT_SORT, Sort.by(Sort.Direction.DESC, "movementDate"));
        return PageResponse.of(movements.findAll((root, query, cb) -> new Filters<InventoryMovement>(root, cb)
                .search(paging.q(), "lotNumber", "serialNumber", "reason", "referenceService",
                        "product.sku", "product.name")
                .equal("warehouseId", filter.warehouseId())
                .equal("product.id", filter.productId())
                .equal("product.categoryId", filter.categoryId())
                .equal("product.brandId", filter.brandId())
                .equal("internalLocationId", filter.internalLocationId())
                .equal("operationType", filter.type())
                .equal("cancelled", filter.cancelled())
                .between("movementDate", filter.dateFrom(), filter.dateTo())
                .build(), page), movementQuery::toResponse);
    }

    public record Paging(Integer page, Integer size, String sort, String q) {
        Pageable toPageable(PageQuery query, Map<String, String> allowed, Sort fallback) {
            return query.of(page, size, sort, allowed, fallback);
        }
    }

    public record MovementFilter(Long warehouseId, Long productId, Long categoryId, Long brandId,
                                 Long internalLocationId, OperationType type, Boolean cancelled,
                                 LocalDate dateFrom, LocalDate dateTo) {
    }
}
