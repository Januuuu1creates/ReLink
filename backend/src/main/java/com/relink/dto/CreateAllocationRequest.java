package com.relink.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Request payload for creating a donation allocation.
 * NGO identity is always derived from the authenticated JWT principal.
 */
public record CreateAllocationRequest(
        @NotNull(message = "Donation ID is required")
        Long donationId,

        @NotNull(message = "Request ID is required")
        Long requestId,

        @NotNull(message = "Allocated quantity is required")
        @Min(value = 1, message = "Allocated quantity must be at least 1")
        Integer allocatedQuantity
) {
}
