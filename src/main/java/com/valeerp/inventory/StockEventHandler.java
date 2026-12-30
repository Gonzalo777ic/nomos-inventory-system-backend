package com.valeerp.inventory;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.valeerp.inventory.StockIntegrationController.StockCommand;
import com.valeerp.inventory.reservation.DocumentReservationService;
import com.valeerp.inventory.service.model.InventoryBookRefs;
import com.valeerp.inventory.service.model.InventoryMovement;
import com.valeerp.inventory.service.model.MovementType;
import com.valeerp.inventory.service.repository.InventoryMovementRepository;
import com.valeerp.kernel.Currency;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import com.valeerp.outbox.AccountingEvent;
import com.valeerp.outbox.IntegrationEventHandler;
import com.valeerp.outbox.IntegrationEvents;
import com.valeerp.outbox.OutboxPublisher;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;

/** Aplica los movimientos de stock recibidos y publica su costo de ventas. */
@Component
public class StockEventHandler implements IntegrationEventHandler {

    private final StockIntegrationService integrationService;
    private final DocumentReservationService reservations;
    private final StockService stockService;
    private final InventoryMovementRepository movementRepository;
    private final OutboxPublisher outbox;
    private final ObjectMapper mapper;
    private final Clock clock;

    public StockEventHandler(StockIntegrationService integrationService, DocumentReservationService reservations,
                             StockService stockService, InventoryMovementRepository movementRepository,
                             OutboxPublisher outbox, ObjectMapper mapper, Clock clock) {
        this.integrationService = integrationService;
        this.reservations = reservations;
        this.stockService = stockService;
        this.movementRepository = movementRepository;
        this.outbox = outbox;
        this.mapper = mapper;
        this.clock = clock;
    }

    @Override
    public Set<String> eventTypes() {
        return Set.of(IntegrationEvents.STOCK_ISSUE, IntegrationEvents.STOCK_RESTOCK, IntegrationEvents.STOCK_REVERSE);
    }

    @Override
    public void handle(String eventType, JsonNode payload) {
        StockCommand command = read(payload);
        String service = command.referenceService();
        switch (eventType) {
            case IntegrationEvents.STOCK_ISSUE -> {
                OperationType type = MovementType.fromToken(command.type()).toOperationType();
                if (!reservations.consume(service, command.referenceId(), type, command.reason())) {
                    integrationService.issue(command, type);
                }
                if (InventoryBookRefs.isSaleDocument(service)) {
                    publishCost(IntegrationEvents.COGS_RECORDED, command, service, command.referenceId());
                }
            }
            case IntegrationEvents.STOCK_RESTOCK -> {
                integrationService.restock(command);
                String saleService = InventoryBookRefs.saleOfReturn(service);
                if (saleService != null) {
                    publishCost(IntegrationEvents.COGS_RETURNED, command, saleService, command.sourceReferenceId());
                }
            }
            case IntegrationEvents.STOCK_REVERSE -> {
                if (InventoryBookRefs.isSaleDocument(service)) {
                    reservations.release(service, command.referenceId());
                }
                stockService.reverseReference(command.referenceId(), service, command.reason());
                if (InventoryBookRefs.isSaleDocument(service)) {
                    outbox.publish(IntegrationEvents.COGS_CANCELLED, key(service, command.referenceId()),
                            new AccountingEvent(command.referenceId(), command.referenceId(), null,
                                    command.companyId(), today(), Currency.PEN.code(), BigDecimal.ZERO,
                                    BigDecimal.ZERO, BigDecimal.ZERO, service, null));
                }
            }
            default -> throw new DomainException("Evento de stock desconocido: " + eventType);
        }
    }

    private void publishCost(String type, StockCommand command, String saleService, Long saleId) {
        List<InventoryMovement> movements = movementRepository.findByReferenceServiceAndReferenceId(
                command.referenceService(), command.referenceId());
        Money cost = null;
        for (InventoryMovement movement : movements) {
            Money unit = movement.getUnitCost();
            if (movement.isCancelled() || unit == null) {
                continue;
            }
            Money line = unit.times(Math.abs(movement.getQuantityChange()));
            cost = cost == null ? line : cost.plus(line);
        }
        if (cost == null || cost.isZero()) {
            return;
        }
        outbox.publish(type, key(saleService, saleId == null ? command.referenceId() : saleId),
                new AccountingEvent(command.referenceId(), saleId, null, command.companyId(), today(),
                        cost.currencyCode(), cost.amount(), BigDecimal.ZERO, cost.amount(), saleService, null));
    }

    private StockCommand read(JsonNode payload) {
        try {
            return mapper.treeToValue(payload, StockCommand.class);
        } catch (JsonProcessingException ex) {
            throw new DomainException("Movimiento de stock inválido: " + ex.getOriginalMessage());
        }
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(ZoneId.systemDefault()));
    }

    private static String key(String saleService, Long saleId) {
        return InventoryBookRefs.POS.equals(saleService) ? "COGS-POS-" + saleId : "COGS-" + saleId;
    }
}
