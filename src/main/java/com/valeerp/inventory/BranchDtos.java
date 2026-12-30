package com.valeerp.inventory;

import java.time.Instant;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public final class BranchDtos {

    private BranchDtos() {
    }

    public record BranchResponse(
            Long id,
            Long companyId,
            String code,
            String name,
            String address,
            Instant createdAt, String createdBy, Instant updatedAt, String updatedBy) {
    }

    public record CreateBranchRequest(
            @NotNull Long companyId,
            @NotBlank String code,
            @NotBlank String name,
            String address
    ) {
    }

    public record AssignBranchRequest(Long branchId) {
    }

    public record UpdateBranchRequest(
            @NotBlank String code,
            @NotBlank String name,
            String address
    ) {
    }
}
