package com.valeerp.inventory.reservation;

import java.time.Instant;
import java.util.List;

public final class ReservationDtos {

    private ReservationDtos() {
    }

    public record ReservationLine(Long productId, int quantity) {
    }

    /** {@code branchId} nulo usa el almacén principal. */
    public record ReservationRequest(String referenceService, Long referenceId, Long branchId,
                                     List<ReservationLine> lines, Long companyId) {
    }

    public record AllocationView(Long quantId, Long productId, String lotNumber, int quantity) {
    }

    public record ReservationResponse(Long id, String status, Long warehouseId, Instant expiresAt,
                                      List<AllocationView> allocations, Long companyId) {
        static ReservationResponse from(DocumentReservation reservation) {
            return new ReservationResponse(reservation.getId(), reservation.getStatus().name(),
                    reservation.getWarehouseId(), reservation.getExpiresAt(),
                    reservation.getLines().stream().map(line -> new AllocationView(line.getQuantId(),
                            line.getProductId(), line.getLotNumber(), line.getQuantity())).toList(),
                    reservation.getCompanyId());
        }
    }
}
