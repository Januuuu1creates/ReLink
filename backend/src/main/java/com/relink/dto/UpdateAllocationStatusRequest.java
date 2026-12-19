package com.relink.dto;

import com.relink.model.AllocationStatus;
import jakarta.validation.constraints.NotNull;

/**
 * Request payload for updating the lifecycle status of an allocation.
 */
public record UpdateAllocationStatusRequest(
        @NotNull(message = "Status is required")
        AllocationStatus status
) {
}
