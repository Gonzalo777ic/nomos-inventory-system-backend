package com.valeerp.catalog.web;

import com.valeerp.kernel.security.RequiresPermission;
import com.valeerp.kernel.security.WritePermission;
import com.valeerp.catalog.model.ProductAttributeValue;
import com.valeerp.catalog.model.ProductAttributeValue.ProductAttributeValueId;
import com.valeerp.catalog.model.dto.BulkAttributeValueDTO;
import com.valeerp.catalog.model.dto.ProductWithAttributeDTO;
import com.valeerp.catalog.repository.ProductAttributeValueRepository;
import com.valeerp.catalog.repository.ProductAttributeRepository;
import com.valeerp.catalog.repository.ProductRepository;
import com.valeerp.kernel.Actors;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.error.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import java.time.Clock;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;
import java.util.List;

@RestController
@RequestMapping("/api/inventory/product-attribute-values")
@RequiredArgsConstructor
public class ProductAttributeValueController {

    private final ProductAttributeValueRepository pavRepository;
    private final ProductRepository productRepository;
    private final ProductAttributeRepository attributeRepository;
    private final Clock clock;

    @GetMapping("/product/{productId}")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_VENDOR', 'ROLE_SUPPLIER')")
    public ResponseEntity<List<ProductAttributeValue>> getAttributeValuesByProduct(@PathVariable Long productId) {
        List<ProductAttributeValue> values = pavRepository.findByProductId(productId);
        return ResponseEntity.ok(values);
    }

    @GetMapping("/product/{productId}/attribute/{attributeId}")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_VENDOR', 'ROLE_SUPPLIER')")
    public ResponseEntity<List<ProductAttributeValue>> getAttributeValueByProductAndAttribute(
            @PathVariable Long productId,
            @PathVariable Long attributeId) {
        List<ProductAttributeValue> values = pavRepository.findByProductIdAndAttributeId(productId, attributeId);


        return ResponseEntity.ok(values);
    }


    @RequiresPermission(WritePermission.CATALOG_PRODUCT_ATTRIBUTE_CREATE)
    @PostMapping
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @Transactional
    public ResponseEntity<?> addProductAttributeValue(@Valid @RequestBody ProductAttributeValue attributeValue) {

        requireReferences(attributeValue.getProductId(), attributeValue.getAttributeId());
        ProductAttributeValueId id = new ProductAttributeValueId(attributeValue.getProductId(), attributeValue.getAttributeId());
        if (pavRepository.existsById(id)) {
            throw ApiException.conflict("Ya existe un valor para el atributo " + attributeValue.getAttributeId() +
                    " en el producto " + attributeValue.getProductId() + ". Use PUT para actualizar.");
        }
        ProductAttributeValue savedAttributeValue = store(attributeValue.getProductId(),
                attributeValue.getAttributeId(), attributeValue.getValue());
        return ResponseEntity.status(HttpStatus.CREATED).body(savedAttributeValue);
    }

    @RequiresPermission(WritePermission.CATALOG_PRODUCT_ATTRIBUTE_WRITE)
    @PutMapping("/{productId}/{attributeId}")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ResponseEntity<ProductAttributeValue> updateProductAttributeValue(
            @PathVariable Long productId,
            @PathVariable Long attributeId,
            @Valid @RequestBody ProductAttributeValue attributeValueDetails) {

        ProductAttributeValueId id = new ProductAttributeValueId(productId, attributeId);

        ProductAttributeValue attributeValue = require(id);
        attributeValue.changeValue(attributeValueDetails.getValue());
        return ResponseEntity.ok(pavRepository.save(attributeValue));
    }

    @RequiresPermission(WritePermission.CATALOG_PRODUCT_ATTRIBUTE_UNLINK)
    @PostMapping("/{productId}/{attributeId}/retire")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @Transactional
    public ResponseEntity<Void> retireProductAttributeValue(
            @PathVariable Long productId,
            @PathVariable Long attributeId) {

        ProductAttributeValueId id = new ProductAttributeValueId(productId, attributeId);
        ProductAttributeValue attributeValue = require(id);
        attributeValue.retire(Actors.current(), Instant.now(clock));
        pavRepository.save(attributeValue);
        return ResponseEntity.noContent().build();
    }

    /** Compatibilidad: ejecuta la baja lógica. */
    @RequiresPermission(WritePermission.CATALOG_PRODUCT_ATTRIBUTE_UNLINK)
    @DeleteMapping("/{productId}/{attributeId}")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @Transactional
    public ResponseEntity<Void> deleteProductAttributeValue(
            @PathVariable Long productId,
            @PathVariable Long attributeId) {
        return retireProductAttributeValue(productId, attributeId);
    }


    @GetMapping("/attribute/{attributeId}/details")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_VENDOR', 'ROLE_SUPPLIER')")
    public ResponseEntity<List<ProductWithAttributeDTO>> getProductsByAttributeDetails(@PathVariable Long attributeId) {
        List<ProductWithAttributeDTO> details = pavRepository.findProductsByAttributeId(attributeId);
        return ResponseEntity.ok(details);
    }


    @RequiresPermission(WritePermission.CATALOG_PRODUCT_ATTRIBUTE_WRITE)
    @PostMapping("/bulk")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ResponseEntity<?> bulkAssignAttributes(@RequestBody BulkAttributeValueDTO payload) {

        if (payload.getProductIds() == null || payload.getProductIds().isEmpty()) {
            throw new DomainException("Debe seleccionar al menos un producto.");
        }

        int successCount = 0;
        for (Long productId : payload.getProductIds()) {
            try {
                requireReferences(productId, payload.getAttributeId());
                store(productId, payload.getAttributeId(), payload.getValue());
                successCount++;
            } catch (Exception e) {
                System.err.println("Error asignando a producto " + productId);
            }
        }

        return ResponseEntity.ok().body("Atributo asignado correctamente a " + successCount + " productos.");
    }

    private ProductAttributeValue store(Long productId, Long attributeId, String value) {
        pavRepository.restoreRetired(productId, attributeId, com.valeerp.kernel.company.CompanyContext.current());
        ProductAttributeValue stored = pavRepository.findById(new ProductAttributeValueId(productId, attributeId))
                .map(existing -> {
                    existing.changeValue(value);
                    return existing;
                })
                .orElseGet(() -> ProductAttributeValue.assign(productId, attributeId, value));
        return pavRepository.save(stored);
    }

    private void requireReferences(Long productId, Long attributeId) {
        if (productId == null || !productRepository.existsById(productId)) {
            throw new DomainException("Producto no encontrado");
        }
        if (attributeId == null || !attributeRepository.existsById(attributeId)) {
            throw new DomainException("Atributo no encontrado");
        }
    }

    private ProductAttributeValue require(ProductAttributeValueId id) {
        return pavRepository.findById(id).orElseThrow(() -> ApiException.notFound("Valor de atributo no encontrado"));
    }
}
