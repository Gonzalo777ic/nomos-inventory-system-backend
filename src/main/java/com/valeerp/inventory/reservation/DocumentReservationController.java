package com.valeerp.inventory.reservation;

import com.valeerp.inventory.reservation.ReservationDtos.ReservationRequest;
import com.valeerp.inventory.reservation.ReservationDtos.ReservationResponse;
import com.valeerp.kernel.company.CompanyContext;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/integration/stock/reservations")
public class DocumentReservationController {

    private final DocumentReservationService service;

    public DocumentReservationController(DocumentReservationService service) {
        this.service = service;
    }

    @PostMapping
    public ReservationResponse reserve(@RequestBody ReservationRequest request) {
        if (request.companyId() != null) {
            CompanyContext.bind(request.companyId());
        }
        return service.reserve(request);
    }

    @PostMapping("/{referenceService}/{referenceId}/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void confirm(@PathVariable String referenceService, @PathVariable Long referenceId) {
        service.confirm(referenceService, referenceId);
    }

    @PostMapping("/{referenceService}/{referenceId}/release")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void release(@PathVariable String referenceService, @PathVariable Long referenceId) {
        service.release(referenceService, referenceId);
    }
}
