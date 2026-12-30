package com.valeerp.procurement;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/procurement/vendor-bills")
public class ThreeWayMatchController {

    private final ThreeWayMatchService service;

    public ThreeWayMatchController(ThreeWayMatchService service) {
        this.service = service;
    }

    @GetMapping("/{id}/three-way-match")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_COMPRAS')")
    public ThreeWayMatch.Result match(@PathVariable Long id) {
        return service.match(id);
    }
}
