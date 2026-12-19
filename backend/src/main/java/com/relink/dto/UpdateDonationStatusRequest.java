package com.relink.dto;

import com.relink.model.DonationStatus;
import jakarta.validation.constraints.NotNull;

/**
 * Request payload for updating the lifecycle status of a donation.
 */
public record UpdateDonationStatusRequest(
        @NotNull(message = "Status is required")
        DonationStatus status
) {
}
