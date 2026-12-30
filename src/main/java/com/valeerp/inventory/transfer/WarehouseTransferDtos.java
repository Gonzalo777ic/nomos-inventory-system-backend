package com.valeerp.inventory.transfer;

import com.valeerp.kernel.Money;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class WarehouseTransferDtos {

    private WarehouseTransferDtos() {
    }

    public record LineRequest(
            @NotNull Long productId,
            @Min(1) int quantity,
            Long sourceQuantId,
            Long sourceLocationId,
            Long destinationLocationId
    ) {
    }

    public record CreateRequest(
            @NotBlank @Size(max = 40) String code,
            @NotNull Long sourceWarehouseId,
            @NotNull Long destinationWarehouseId,
            @Size(max = 255) String notes,
            @NotEmpty @Valid List<LineRequest> lines
    ) {
    }

    public record TransitRequest(@Size(max = 120) String carrierReference) {
    }

    public record ReceiveRequest(Long destinationLocationId) {
    }

    public record LineResponse(
            Long id,
            Long productId,
            int quantity,
            Long sourceQuantId,
            Long sourceLocationId,
            Long destinationLocationId,
            String lotNumber,
            String serialNumber,
            LocalDate expirationDate,
            Money unitCost
    ) {
    }

    public record Response(
            Long id,
            String code,
            Long sourceWarehouseId,
            Long destinationWarehouseId,
            WarehouseTransferStatus status,
            String notes,
            String carrierReference,
            Instant createdAt,
            String createdBy,
            Instant sentAt,
            Instant inTransitAt,
            Instant receivedAt,
            Instant cancelledAt,
            List<LineResponse> lines
    ) {
        static Response from(WarehouseTransfer transfer) {
            return new Response(transfer.getId(), transfer.getCode(), transfer.getSourceWarehouseId(),
                    transfer.getDestinationWarehouseId(), transfer.getStatus(), transfer.getNotes(),
                    transfer.getCarrierReference(), transfer.getCreatedAt(), transfer.getCreatedBy(),
                    transfer.getSentAt(), transfer.getInTransitAt(), transfer.getReceivedAt(),
                    transfer.getCancelledAt(),
                    transfer.getLines().stream().map(line -> new LineResponse(line.getId(), line.getProductId(),
                            line.getQuantity(), line.getSourceQuantId(), line.getSourceLocationId(),
                            line.getDestinationLocationId(), line.getLotNumber(), line.getSerialNumber(),
                            line.getExpirationDate(), line.getUnitCost())).toList());
        }
    }
}
