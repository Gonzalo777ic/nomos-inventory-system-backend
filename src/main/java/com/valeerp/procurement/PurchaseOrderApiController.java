package com.valeerp.procurement;

import com.valeerp.kernel.security.RequiresPermission;
import com.valeerp.kernel.security.WritePermission;
import com.valeerp.procurement.PurchaseOrderDtos.CreatePurchaseOrderRequest;
import com.valeerp.procurement.PurchaseOrderDtos.PurchaseOrderResponse;
import com.valeerp.procurement.PurchaseOrderDtos.ReceivePurchaseOrderRequest;
import com.valeerp.kernel.idempotency.IdempotencyService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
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
@RequestMapping("/api/procurement/purchase-orders")
public class PurchaseOrderApiController {

    private static final String RECEIVE_OPERATION = "purchase_order.receive";

    private final PurchaseOrderService purchaseOrderService;
    private final IdempotencyService idempotency;

    public PurchaseOrderApiController(PurchaseOrderService purchaseOrderService, IdempotencyService idempotency) {
        this.purchaseOrderService = purchaseOrderService;
        this.idempotency = idempotency;
    }

    @GetMapping
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_COMPRAS', 'ROLE_VENDOR', 'ROLE_SUPPLIER')")
    public List<PurchaseOrderResponse> list() { return purchaseOrderService.list(); }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_COMPRAS', 'ROLE_VENDOR', 'ROLE_SUPPLIER')")
    public PurchaseOrderResponse get(@PathVariable Long id) { return purchaseOrderService.get(id); }

    @RequiresPermission(WritePermission.PURCHASE_ORDER_CREATE)
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_COMPRAS')")
    public PurchaseOrderResponse create(@Valid @RequestBody CreatePurchaseOrderRequest request) { return purchaseOrderService.create(request); }

    @RequiresPermission(WritePermission.PURCHASE_ORDER_WRITE)
    @PutMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_COMPRAS')")
    public PurchaseOrderResponse update(@PathVariable Long id, @Valid @RequestBody CreatePurchaseOrderRequest request) { return purchaseOrderService.update(id, request); }

    @RequiresPermission(WritePermission.PURCHASE_ORDER_CREATE)
    @PostMapping("/{id}/duplicate")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_COMPRAS')")
    public PurchaseOrderResponse duplicate(@PathVariable Long id) { return purchaseOrderService.duplicate(id); }

    @RequiresPermission(WritePermission.PURCHASE_ORDER_CREATE)
    @PostMapping("/from-last-purchase/{supplierId}")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_COMPRAS')")
    public PurchaseOrderResponse fromLastPurchase(@PathVariable Long supplierId) { return purchaseOrderService.repeatLastPurchase(supplierId); }

    @RequiresPermission(WritePermission.PURCHASE_ORDER_WRITE)
    @PostMapping("/{id}/submit")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_COMPRAS')")
    public PurchaseOrderResponse submit(@PathVariable Long id) { return purchaseOrderService.submit(id); }

    @RequiresPermission(WritePermission.PURCHASE_APPROVAL_WRITE)
    @PostMapping("/{id}/approve")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_COMPRAS')")
    public PurchaseOrderResponse approve(@PathVariable Long id) { return purchaseOrderService.approve(id); }

    @RequiresPermission(WritePermission.PURCHASE_APPROVAL_WRITE)
    @PostMapping("/{id}/reject-approval")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_COMPRAS')")
    public PurchaseOrderResponse rejectApproval(@PathVariable Long id) { return purchaseOrderService.rejectApproval(id); }

    @RequiresPermission(WritePermission.PURCHASE_ORDER_WRITE)
    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_COMPRAS')")
    public PurchaseOrderResponse cancel(@PathVariable Long id) { return purchaseOrderService.cancel(id); }

    @RequiresPermission(WritePermission.PURCHASE_ORDER_WRITE)
    @PostMapping("/{id}/reopen-draft")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_COMPRAS')")
    public PurchaseOrderResponse reopenDraft(@PathVariable Long id) {
        return purchaseOrderService.reopenDraft(id);
    }

    @RequiresPermission(WritePermission.PURCHASE_RECEIPT_CREATE)
    @PostMapping("/{id}/receive")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_COMPRAS', 'ROLE_VENDOR')")
    public ResponseEntity<PurchaseOrderResponse> receive(
            @PathVariable Long id,
            @RequestHeader(name = IdempotencyService.HEADER, required = false) String idempotencyKey,
            @Valid @RequestBody ReceivePurchaseOrderRequest request) {
        IdempotencyService.Outcome<PurchaseOrderResponse> outcome = idempotency.execute(idempotencyKey,
                RECEIVE_OPERATION, new ReceiptCommand(id, request), PurchaseOrderResponse.class,
                () -> purchaseOrderService.receive(id, request));
        return ResponseEntity.ok()
                .header(IdempotencyService.REPLAY_HEADER, String.valueOf(outcome.replayed()))
                .body(outcome.body());
    }

    private record ReceiptCommand(Long purchaseOrderId, ReceivePurchaseOrderRequest receipt) {
    }
}
