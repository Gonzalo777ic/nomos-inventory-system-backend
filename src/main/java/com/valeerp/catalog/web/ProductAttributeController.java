package com.valeerp.catalog.web;

import com.valeerp.kernel.security.RequiresPermission;
import com.valeerp.kernel.security.WritePermission;
import com.valeerp.catalog.model.ProductAttribute;
import com.valeerp.catalog.repository.ProductAttributeRepository;
import com.valeerp.kernel.error.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;
import java.util.List;

@RestController
@RequestMapping("/api/inventory/attributes")
@RequiredArgsConstructor
public class ProductAttributeController {

    private final ProductAttributeRepository attributeRepository;

    @GetMapping
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_VENDOR', 'ROLE_SUPPLIER')")
    public ResponseEntity<List<ProductAttribute>> getAllAttributes() {
        return ResponseEntity.ok(attributeRepository.findAll());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_VENDOR', 'ROLE_SUPPLIER')")
    public ResponseEntity<ProductAttribute> getAttributeById(@PathVariable Long id) {
        return ResponseEntity.ok(require(id));
    }

    @RequiresPermission(WritePermission.CATALOG_ATTRIBUTE_CREATE)
    @PostMapping
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ResponseEntity<?> createAttribute(@Valid @RequestBody ProductAttribute attribute) {
        if (attributeRepository.existsByName(attribute.getName())) {
            throw ApiException.conflict("Ya existe un atributo con el nombre: " + attribute.getName());
        }
        ProductAttribute savedAttribute = attributeRepository.save(
                ProductAttribute.define(attribute.getName(), attribute.getDataType()));
        return ResponseEntity.status(HttpStatus.CREATED).body(savedAttribute);
    }

    @RequiresPermission(WritePermission.CATALOG_ATTRIBUTE_WRITE)
    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ResponseEntity<?> updateAttribute(@PathVariable Long id, @Valid @RequestBody ProductAttribute attributeDetails) {
        ProductAttribute attribute = require(id);
        if (!attribute.getName().equals(attributeDetails.getName()) && attributeRepository.existsByName(attributeDetails.getName())) {
            throw ApiException.conflict("Ya existe otro atributo con el nombre: " + attributeDetails.getName());
        }
        attribute.redefine(attributeDetails.getName(), attributeDetails.getDataType());
        return ResponseEntity.ok(attributeRepository.save(attribute));
    }

    @RequiresPermission(WritePermission.CATALOG_ATTRIBUTE_UNLINK)
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ResponseEntity<Void> deleteAttribute(@PathVariable Long id) {
        ProductAttribute attribute = require(id);
        attribute.retire(com.valeerp.kernel.Actors.current(), java.time.Instant.now());
        attributeRepository.save(attribute);
        return ResponseEntity.noContent().build();
    }

    private ProductAttribute require(Long id) {
        return attributeRepository.findById(id).orElseThrow(() -> ApiException.notFound("Atributo no encontrado"));
    }
}
