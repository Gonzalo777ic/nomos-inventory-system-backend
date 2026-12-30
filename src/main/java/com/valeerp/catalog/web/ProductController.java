package com.valeerp.catalog.web;

import com.valeerp.kernel.security.RequiresPermission;
import com.valeerp.kernel.security.WritePermission;
import com.valeerp.integration.CatalogStockPort;
import com.valeerp.catalog.model.CatalogMoneySupport;
import com.valeerp.catalog.CatalogProductDtos.CreateProductRequest;
import com.valeerp.catalog.CatalogProductDtos.ProductResponse;
import com.valeerp.catalog.CatalogProductDtos.UpdateProductRequest;
import com.valeerp.catalog.CatalogProductService;
import com.valeerp.catalog.ProductCatalogDtos.ApplyCostRequest;
import com.valeerp.kernel.Money;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/inventory/products")
public class ProductController {

    private final CatalogProductService catalogProductService;
    private final CatalogStockPort stock;

    public ProductController(CatalogProductService catalogProductService,
                             CatalogStockPort stock) {
        this.catalogProductService = catalogProductService;
        this.stock = stock;
    }

    @GetMapping
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_VENDOR', 'ROLE_SUPPLIER', 'ROLE_INVENTORY_MANAGER', 'ROLE_COMPRAS')")
    public List<ProductResponse> getAllProducts() {
        return catalogProductService.listAll();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_VENDOR', 'ROLE_SUPPLIER', 'ROLE_INVENTORY_MANAGER', 'ROLE_COMPRAS')")
    public ProductResponse getProductById(@PathVariable Long id) {
        return catalogProductService.get(id);
    }

    @RequiresPermission(WritePermission.CATALOG_PRODUCT_CREATE)
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ProductResponse createProduct(@Valid @RequestBody CreateProductRequest request) {
        return catalogProductService.create(request);
    }

    @RequiresPermission(WritePermission.CATALOG_PRODUCT_WRITE)
    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ProductResponse updateProduct(@PathVariable Long id,
                                         @Valid @RequestBody UpdateProductRequest request) {
        return catalogProductService.update(id, request);
    }

    @RequiresPermission(WritePermission.CATALOG_PRODUCT_WRITE)
    @PostMapping("/{id}/cost/incoming")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ProductResponse applyIncomingCost(@PathVariable Long id,
                                             @Valid @RequestBody ApplyCostRequest request) {
        Money unitCost = CatalogMoneySupport.ofAmount(request.unitCostAmount(), request.unitCostCurrency());
        return catalogProductService.applyIncomingCost(
                id, unitCost, request.onHandQtyBefore(), request.incomingQty());
    }

    @RequiresPermission(WritePermission.CATALOG_PRODUCT_UNLINK)
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public void retireProduct(@PathVariable Long id) {
        catalogProductService.retire(id);
    }

    @GetMapping("/{id}/stock")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_VENDOR', 'ROLE_SUPPLIER', 'ROLE_INVENTORY_MANAGER')")
    public Integer getProductTotalStock(@PathVariable Long id) {
        catalogProductService.get(id);
        return stock.onHand(id);
    }
}
