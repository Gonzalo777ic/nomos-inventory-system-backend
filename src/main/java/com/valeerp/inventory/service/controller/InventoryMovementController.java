package com.valeerp.inventory.service.controller;

import com.valeerp.kernel.security.RequiresPermission;
import com.valeerp.kernel.security.WritePermission;
import com.valeerp.inventory.MovementQueryService;
import com.valeerp.inventory.StockDtos.CreateMovementRequest;
import com.valeerp.inventory.StockDtos.MovementResponse;
import com.valeerp.inventory.StockDtos.NamedLotMovementRequest;
import com.valeerp.kernel.idempotency.IdempotencyService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/inventory-movements")
public class InventoryMovementController {

    private static final String RECEIVE_OPERATION = "inventory_movement.receive";

    private final MovementQueryService movementQueryService;
    private final IdempotencyService idempotency;

    public InventoryMovementController(MovementQueryService movementQueryService, IdempotencyService idempotency) {
        this.movementQueryService = movementQueryService;
        this.idempotency = idempotency;
    }

    @GetMapping
    public List<MovementResponse> getAllMovements() {
        return movementQueryService.listAll();
    }

    @GetMapping("/{id}")
    public MovementResponse getMovementById(@PathVariable Long id) {
        return movementQueryService.get(id);
    }

    @RequiresPermission(WritePermission.INVENTORY_MOVEMENT_CREATE)
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MovementResponse createMovement(@Valid @RequestBody CreateMovementRequest request) {
        return movementQueryService.create(request);
    }

    @RequiresPermission(WritePermission.INVENTORY_MOVEMENT_CREATE)
    @PostMapping("/receive")
    public ResponseEntity<MovementResponse> receive(
            @RequestHeader(name = IdempotencyService.HEADER, required = false) String idempotencyKey,
            @Valid @RequestBody NamedLotMovementRequest request) {
        IdempotencyService.Outcome<MovementResponse> outcome = idempotency.execute(idempotencyKey,
                RECEIVE_OPERATION, request, MovementResponse.class, () -> movementQueryService.receiveNamed(request));
        return ResponseEntity.status(HttpStatus.CREATED)
                .header(IdempotencyService.REPLAY_HEADER, String.valueOf(outcome.replayed()))
                .body(outcome.body());
    }

    @RequiresPermission(WritePermission.INVENTORY_MOVEMENT_CREATE)
    @PostMapping("/issue")
    @ResponseStatus(HttpStatus.CREATED)
    public MovementResponse issue(@Valid @RequestBody NamedLotMovementRequest request) {
        return movementQueryService.issueNamed(request);
    }

    @GetMapping("/product/{productId}")
    public List<MovementResponse> getMovementsByProduct(@PathVariable Long productId) {
        return movementQueryService.byProduct(productId);
    }
}
