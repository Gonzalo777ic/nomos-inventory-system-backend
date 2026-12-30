package com.valeerp.procurement.web;

import com.valeerp.procurement.SupplierAudit;
import com.valeerp.procurement.SupplierRegistrationService;
import com.valeerp.audit.AuditSnapshot;
import org.springframework.transaction.annotation.Transactional;
import com.valeerp.kernel.security.RequiresPermission;
import com.valeerp.kernel.security.WritePermission;
import com.valeerp.procurement.model.Supplier;
import com.valeerp.procurement.repository.SupplierRepository;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

/**
 * Controlador REST para la gestión de proveedores (Supplier).
 * Base URL: /api/v1/suppliers
 *
 * NOTA: La lógica de negocio se maneja directamente en el controlador
 * para seguir la arquitectura del proyecto existente (sin capa de Service).
 */
@RestController
@RequestMapping("/api/v1/suppliers")
public class SupplierController {

    private final SupplierRepository supplierRepository;
    private final SupplierAudit audit;
    private final SupplierRegistrationService registration;

    @Autowired
    public SupplierController(SupplierRepository supplierRepository, SupplierAudit audit,
                              SupplierRegistrationService registration) {
        this.supplierRepository = supplierRepository;
        this.audit = audit;
        this.registration = registration;
    }

    /**
     * GET /api/v1/suppliers : Obtener todos los proveedores.
     */
    @GetMapping
    public ResponseEntity<List<Supplier>> getAllSuppliers() {
        List<Supplier> suppliers = supplierRepository.findAll();
        return ResponseEntity.ok(suppliers);
    }

    /**
     * GET /api/v1/suppliers/{id} : Obtener un proveedor por su ID.
     */
    @GetMapping("/{id}")
    public ResponseEntity<Supplier> getSupplierById(@PathVariable Long id) {
        Supplier supplier = supplierRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Proveedor con ID " + id + " no encontrado")
                );
        return ResponseEntity.ok(supplier);
    }

    /**
     * POST /api/v1/suppliers : Crear un nuevo proveedor.
     * Incluye validación de unicidad del taxId.
     */
    @RequiresPermission(WritePermission.PURCHASE_SUPPLIER_CREATE)
    @PostMapping
    @Transactional
    public ResponseEntity<Supplier> createSupplier(@Valid @RequestBody Supplier supplier) {

        if (registration.isRegistered(supplier.getTaxId())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Ya existe un proveedor con el taxId: " + supplier.getTaxId()
            );
        }

        return new ResponseEntity<>(registration.register(supplier), HttpStatus.CREATED);
    }

    /**
     * PUT /api/v1/suppliers/{id} : Actualizar un proveedor existente.
     * Incluye validación de unicidad del taxId si cambia.
     */
    @RequiresPermission(WritePermission.PURCHASE_SUPPLIER_WRITE)
    @PutMapping("/{id}")
    @Transactional
    public ResponseEntity<Supplier> updateSupplier(@PathVariable Long id, @Valid @RequestBody Supplier supplierDetails) {
        Supplier supplier = supplierRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Proveedor con ID " + id + " no encontrado para actualizar")
                );

        if (!supplier.getTaxId().equals(supplierDetails.getTaxId())) {
            Optional<Supplier> existingSupplier = supplierRepository.findByTaxId(supplierDetails.getTaxId());
            if (existingSupplier.isPresent() && !existingSupplier.get().getId().equals(id)) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT, "El nuevo taxId ya está asignado a otro proveedor."
                );
            }
        }

        AuditSnapshot before = SupplierAudit.snapshot(supplier);
        supplier.applyFrom(supplierDetails);

        Supplier updatedSupplier = supplierRepository.saveAndFlush(supplier);
        audit.updated(updatedSupplier, before);
        return ResponseEntity.ok(updatedSupplier);
    }

    /**
     * DELETE /api/v1/suppliers/{id} : Eliminar un proveedor.
     */
    @RequiresPermission(WritePermission.PURCHASE_SUPPLIER_UNLINK)
    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<Void> deleteSupplier(@PathVariable Long id) {
        return supplierRepository.findById(id).map(supplier -> {
            AuditSnapshot before = SupplierAudit.snapshot(supplier);
            supplier.retire(com.valeerp.kernel.Actors.current(), java.time.Instant.now());
            supplierRepository.save(supplier);
            audit.retired(supplier, before);
            return ResponseEntity.noContent().<Void>build();
        }).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Proveedor con ID " + id + " no encontrado para dar de baja"));
    }
}
