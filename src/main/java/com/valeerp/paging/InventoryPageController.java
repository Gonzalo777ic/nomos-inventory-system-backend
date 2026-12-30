package com.valeerp.paging;

import com.valeerp.catalog.CatalogAccess;
import com.valeerp.catalog.CatalogProductDtos.ProductResponse;
import com.valeerp.catalog.browse.CatalogBrowseDtos.VariantFilter;
import com.valeerp.catalog.browse.CatalogPageItem;
import com.valeerp.catalog.browse.CatalogPageRepository.Criteria;
import com.valeerp.catalog.browse.CatalogPageService;
import com.valeerp.catalog.model.ProductType;
import com.valeerp.inventory.OperationType;
import com.valeerp.inventory.StockDtos.MovementResponse;
import com.valeerp.procurement.model.Supplier;
import com.valeerp.kernel.paging.PageResponse;
import com.valeerp.paging.InventoryPageService.MovementFilter;
import com.valeerp.paging.InventoryPageService.Paging;
import com.valeerp.procurement.model.SupplierStanding;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/** Listados paginados que conviven con los listados completos existentes. */
@RestController
public class InventoryPageController {

    private final InventoryPageService service;
    private final CatalogPageService catalog;

    public InventoryPageController(InventoryPageService service, CatalogPageService catalog) {
        this.service = service;
        this.catalog = catalog;
    }

    @GetMapping("/api/inventory/products/page")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_VENDOR', 'ROLE_SUPPLIER', 'ROLE_INVENTORY_MANAGER', 'ROLE_COMPRAS')")
    public PageResponse<ProductResponse> inventoryProducts(
            @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String sort, @RequestParam(required = false) String q,
            @RequestParam(required = false) Long categoryId, @RequestParam(required = false) Long brandId,
            @RequestParam(required = false) Long unitOfMeasureId, @RequestParam(required = false) ProductType type) {
        return service.products(new Paging(page, size, sort, q), categoryId, brandId, unitOfMeasureId, type);
    }

    @GetMapping("/api/catalog/product-masters/page")
    @PreAuthorize(CatalogAccess.READERS)
    public PageResponse<CatalogPageItem> catalogProducts(
            @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String sort, @RequestParam(required = false) String q,
            @RequestParam(required = false) Long categoryId, @RequestParam(required = false) Long brandId,
            @RequestParam(required = false) Long unitOfMeasureId, @RequestParam(required = false) ProductType type,
            @RequestParam(defaultValue = "ALL") VariantFilter variants,
            @RequestParam(defaultValue = "false") boolean includeRetired) {
        return catalog.page(page, size, sort,
                new Criteria(q, categoryId, brandId, unitOfMeasureId, type, variants, includeRetired));
    }

    @GetMapping("/api/v1/suppliers/page")
    public PageResponse<Supplier> suppliers(
            @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String sort, @RequestParam(required = false) String q,
            @RequestParam(required = false) SupplierStanding standing,
            @RequestParam(required = false) String countryCode) {
        return service.suppliers(new Paging(page, size, sort, q), standing, countryCode);
    }

    @GetMapping("/api/v1/inventory-movements/page")
    public PageResponse<MovementResponse> movements(
            @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String sort, @RequestParam(required = false) String q,
            @RequestParam(required = false) Long warehouseId, @RequestParam(required = false) Long productId,
            @RequestParam(required = false) Long categoryId, @RequestParam(required = false) Long brandId,
            @RequestParam(required = false) Long internalLocationId,
            @RequestParam(required = false) OperationType type, @RequestParam(required = false) Boolean cancelled,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo) {
        return service.movements(new Paging(page, size, sort, q), new MovementFilter(warehouseId, productId,
                categoryId, brandId, internalLocationId, type, cancelled, dateFrom, dateTo));
    }
}
