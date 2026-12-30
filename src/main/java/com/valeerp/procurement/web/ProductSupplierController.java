package com.valeerp.procurement.web;

import com.valeerp.kernel.security.RequiresPermission;
import com.valeerp.kernel.security.WritePermission;
import com.valeerp.procurement.model.ProductSupplier;
import com.valeerp.procurement.model.ProductSupplier.ProductSupplierId;
import com.valeerp.procurement.repository.ProductSupplierRepository;
import com.valeerp.catalog.repository.ProductRepository;
import com.valeerp.procurement.repository.SupplierRepository;
import com.valeerp.kernel.Actors;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.error.ApiException;
import lombok.RequiredArgsConstructor;
import java.time.Clock;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/inventory/product-suppliers")
@RequiredArgsConstructor
public class ProductSupplierController {

    private final ProductSupplierRepository psRepository;
    private final ProductRepository productRepository;
    private final SupplierRepository supplierRepository;
    private final Clock clock;


    /**
     * Asegura que si se establece un nuevo proveedor como preferido (isPreferred=true),
     * el proveedor preferido anterior para ese producto sea marcado como isPreferred=false.
     * * NOTA: Este método ahora asume que será llamado desde un método que tiene @Transactional.
     * @param productId ID del producto afectado.
     * @param newPreferredSupplierId ID del proveedor que será el nuevo preferido.
     */
    private void enforceSinglePreferredSupplier(Long productId, Long newPreferredSupplierId) {
        if (newPreferredSupplierId == null) {
            return;
        }


        List<ProductSupplier> existingPreferred = psRepository.findByProductIdAndIsPreferred(productId, true);

        for (ProductSupplier ps : existingPreferred) {

            if (!ps.getSupplierId().equals(newPreferredSupplierId)) {
                ps.dropPreference();
                psRepository.save(ps);
            }
        }
    }


    @GetMapping("/product/{productId}")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_VENDOR', 'ROLE_SUPPLIER')")
    public ResponseEntity<List<ProductSupplier>> getSuppliersByProduct(@PathVariable Long productId) {
        List<ProductSupplier> relations = psRepository.findByProductId(productId);
        return ResponseEntity.ok(relations);
    }

    @RequiresPermission(WritePermission.CATALOG_PRODUCT_SUPPLIER_CREATE)
    @PostMapping
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @Transactional 
    public ResponseEntity<?> addProductSupplier(@Valid @RequestBody ProductSupplier relation) {

        if (!productRepository.existsById(relation.getProductId())
                || !supplierRepository.existsById(relation.getSupplierId())) {
            throw new DomainException("Producto o proveedor no encontrado");
        }
        if (Boolean.TRUE.equals(relation.getIsPreferred())) {
            enforceSinglePreferredSupplier(relation.getProductId(), relation.getSupplierId());
        }

        ProductSupplierId id = new ProductSupplierId(relation.getProductId(), relation.getSupplierId());
        psRepository.restoreRetired(relation.getProductId(), relation.getSupplierId(), com.valeerp.kernel.company.CompanyContext.current());
        Optional<ProductSupplier> existing = psRepository.findById(id);
        if (existing.isPresent()) {
            ProductSupplier current = existing.get();
            current.reviseTerms(relation);
            return ResponseEntity.ok(psRepository.save(current));
        }

        ProductSupplier savedRelation = psRepository.save(
                ProductSupplier.link(relation.getProductId(), relation.getSupplierId(), relation));
        return ResponseEntity.status(HttpStatus.CREATED).body(savedRelation);
    }

    @RequiresPermission(WritePermission.CATALOG_PRODUCT_SUPPLIER_WRITE)
    @PutMapping("/{productId}/{supplierId}")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @Transactional 
    public ResponseEntity<ProductSupplier> updateProductSupplier(
            @PathVariable Long productId,
            @PathVariable Long supplierId,
            @Valid @RequestBody ProductSupplier relationDetails) {

        ProductSupplierId id = new ProductSupplierId(productId, supplierId);

        ProductSupplier relation = require(id);
        if (Boolean.TRUE.equals(relationDetails.getIsPreferred())) {
            enforceSinglePreferredSupplier(productId, supplierId);
        }
        relation.reviseTerms(relationDetails);
        return ResponseEntity.ok(psRepository.save(relation));
    }

    @RequiresPermission(WritePermission.CATALOG_PRODUCT_SUPPLIER_UNLINK)
    @PostMapping("/{productId}/{supplierId}/retire")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @Transactional
    public ResponseEntity<Void> retireProductSupplier(
            @PathVariable Long productId,
            @PathVariable Long supplierId) {

        ProductSupplierId id = new ProductSupplierId(productId, supplierId);
        ProductSupplier relation = require(id);
        relation.dropPreference();
        relation.retire(Actors.current(), Instant.now(clock));
        psRepository.save(relation);
        return ResponseEntity.noContent().build();
    }

    /** Compatibilidad: ejecuta la baja lógica. */
    @RequiresPermission(WritePermission.CATALOG_PRODUCT_SUPPLIER_UNLINK)
    @DeleteMapping("/{productId}/{supplierId}")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @Transactional
    public ResponseEntity<Void> deleteProductSupplier(
            @PathVariable Long productId,
            @PathVariable Long supplierId) {
        return retireProductSupplier(productId, supplierId);
    }

    private ProductSupplier require(ProductSupplierId id) {
        return psRepository.findById(id).orElseThrow(() -> ApiException.notFound("Relación producto-proveedor no encontrada"));
    }
}
