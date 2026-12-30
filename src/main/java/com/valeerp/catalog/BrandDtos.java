package com.valeerp.catalog;

import java.time.Instant;
import jakarta.validation.constraints.NotBlank;

public final class BrandDtos {

    private BrandDtos() {
    }

    public record BrandResponse(Long id, String name, String code, String website, String logoUrl,
            Instant createdAt, String createdBy, Instant updatedAt, String updatedBy) {
    }

    public record CreateBrandRequest(
            @NotBlank String name,
            @NotBlank String code,
            String website,
            String logoUrl
    ) {
    }

    public record UpdateBrandRequest(
            @NotBlank String name,
            @NotBlank String code,
            String website,
            String logoUrl
    ) {
    }
}
