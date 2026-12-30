package com.valeerp.procurement.web;

import com.valeerp.kernel.security.RequiresPermission;
import com.valeerp.kernel.security.WritePermission;
import com.valeerp.catalog.model.Product;
import com.valeerp.procurement.model.PurchaseOrder;
import com.valeerp.procurement.model.PurchaseOrderDetail;
import com.valeerp.catalog.repository.ProductRepository;
import com.valeerp.procurement.repository.PurchaseOrderDetailRepository;
import com.valeerp.procurement.repository.PurchaseOrderRepository;
import com.valeerp.kernel.Actors;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import java.time.Clock;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/**
 * Controlador REST para la gestión del detalle de Órdenes de Compra (PurchaseOrderDetail).
 * Base URL: /api/v1/purchase-order-details
 *
 * NOTA: La lógica de negocio se maneja directamente en el controlador
 * para seguir la arquitectura del proyecto existente (sin capa de Service).
 */
@RestController
@RequestMapping("/api/v1/purchase-order-details")
public class PurchaseOrderDetailController {

    private final PurchaseOrderDetailRepository detailRepository;
    private final PurchaseOrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final Clock clock;

    @Autowired
    public PurchaseOrderDetailController(
            PurchaseOrderDetailRepository detailRepository,
            PurchaseOrderRepository orderRepository,
            ProductRepository productRepository,
            Clock clock) {
        this.clock = clock;
        this.detailRepository = detailRepository;
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
    }

    /**
     * GET /api/v1/purchase-order-details : Obtener todos los detalles de órdenes.
     */
    @GetMapping
    public ResponseEntity<List<PurchaseOrderDetail>> getAllDetails() {
        List<PurchaseOrderDetail> details = detailRepository.findAll();
        return ResponseEntity.ok(details);
    }

    /**
     * GET /api/v1/purchase-order-details/by-order/{orderId} : Obtener detalles por ID de Orden.
     */
    @GetMapping("/by-order/{orderId}")
    public ResponseEntity<List<PurchaseOrderDetail>> getDetailsByOrderId(@PathVariable Long orderId) {

        if (!orderRepository.existsById(orderId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Orden de Compra con ID " + orderId + " no encontrada"
            );
        }
        List<PurchaseOrderDetail> details = detailRepository.findByPurchaseOrderId(orderId);
        return ResponseEntity.ok(details);
    }

    /**
     * POST /api/v1/purchase-order-details : Crear un nuevo detalle de orden.
     * Requiere que el PurchaseOrder y el Product asociados existan.
     */
    @RequiresPermission(WritePermission.PURCHASE_ORDER_LINE_CREATE)
    @PostMapping
    public ResponseEntity<PurchaseOrderDetail> createDetail(@Valid @RequestBody PurchaseOrderDetail detail) {

        Long orderId = detail.getPurchaseOrder().getId();
        PurchaseOrder order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Orden de Compra con ID " + orderId + " no existe")
                );

        Long productId = detail.getProduct().getId();
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Producto con ID " + productId + " no existe")
                );

        PurchaseOrderDetail createdDetail = detailRepository.save(PurchaseOrderDetail.line(order, product,
                detail.getQuantity(), detail.getUnitCost(), detail.getLeadTimeDays(), detail.getPromisedDeliveryDate()));
        return new ResponseEntity<>(createdDetail, HttpStatus.CREATED);
    }

    /**
     * PUT /api/v1/purchase-order-details/{id} : Actualizar un detalle de orden.
     */
    @RequiresPermission(WritePermission.PURCHASE_ORDER_LINE_WRITE)
    @PutMapping("/{id}")
    public ResponseEntity<PurchaseOrderDetail> updateDetail(@PathVariable Long id, @Valid @RequestBody PurchaseOrderDetail detailDetails) {
        PurchaseOrderDetail existingDetail = detailRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Detalle de Orden con ID " + id + " no encontrado para actualizar")
                );

        if (existingDetail.isCancelled()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No se edita una línea anulada");
        }

        if (detailDetails.getPurchaseOrder() != null && !existingDetail.getPurchaseOrder().getId().equals(detailDetails.getPurchaseOrder().getId())) {
            Long newOrderId = detailDetails.getPurchaseOrder().getId();
            PurchaseOrder newOrder = orderRepository.findById(newOrderId)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.BAD_REQUEST, "Nueva Orden de Compra con ID " + newOrderId + " no existe")
                    );
            existingDetail.moveTo(newOrder);
        }

        Product product = existingDetail.getProduct();
        if (detailDetails.getProduct() != null && !existingDetail.getProduct().getId().equals(detailDetails.getProduct().getId())) {
            Long newProductId = detailDetails.getProduct().getId();
            Product newProduct = productRepository.findById(newProductId)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.BAD_REQUEST, "Nuevo Producto con ID " + newProductId + " no existe")
                    );
            product = newProduct;
        }

        existingDetail.revise(product, detailDetails.getQuantity(), detailDetails.getUnitCost());

        PurchaseOrderDetail updatedDetail = detailRepository.save(existingDetail);
        return ResponseEntity.ok(updatedDetail);
    }

    /**
     * Anula una línea de la orden. La línea se conserva con estado CANCELLED.
     */
    @RequiresPermission(WritePermission.PURCHASE_ORDER_LINE_UNLINK)
    @PostMapping("/{id}/cancel")
    @Transactional
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_COMPRAS')")
    public ResponseEntity<PurchaseOrderDetail> cancelDetail(@PathVariable Long id) {
        PurchaseOrderDetail detail = detailRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Detalle de Orden con ID " + id + " no encontrado"));
        PurchaseOrder order = orderRepository.findByIdWithDetailsAndSupplier(detail.getPurchaseOrder().getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Orden de Compra no encontrada"));
        order.cancelDetail(id, Actors.current(), Instant.now(clock));
        orderRepository.save(order);
        return ResponseEntity.ok(detail);
    }

    /** Compatibilidad: la baja de una línea es una anulación. */
    @RequiresPermission(WritePermission.PURCHASE_ORDER_LINE_UNLINK)
    @DeleteMapping("/{id}")
    @Transactional
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_COMPRAS')")
    public ResponseEntity<Void> deleteDetail(@PathVariable Long id) {
        cancelDetail(id);
        return ResponseEntity.noContent().build();
    }
}
