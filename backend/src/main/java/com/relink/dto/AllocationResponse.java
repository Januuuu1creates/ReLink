package com.relink.dto;

import com.relink.model.AllocationStatus;
import com.relink.model.DonationAllocation;

import java.time.LocalDateTime;

/**
 * Safe response DTO for donation allocation details.
 * Never exposes passwords, JWTs, emails, phone numbers, or physical addresses.
 */
public record AllocationResponse(
        Long id,
        Long donationId,
        String donationTitle,
        Long requestId,
        String requestTitle,
        Long donorId,
        String donorName,
        Long ngoId,
        String ngoName,
        Integer allocatedQuantity,
        String unit,
        AllocationStatus status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {

    /**
     * Maps a persisted {@link DonationAllocation} entity to an {@link AllocationResponse}.
     */
    public static AllocationResponse from(DonationAllocation allocation) {
        return new AllocationResponse(
                allocation.getId(),
                allocation.getDonation().getId(),
                allocation.getDonation().getTitle(),
                allocation.getResourceRequest().getId(),
                allocation.getResourceRequest().getTitle(),
                allocation.getDonor().getId(),
                allocation.getDonor().getFullName(),
                allocation.getNgo().getId(),
                allocation.getNgo().getFullName(),
                allocation.getAllocatedQuantity(),
                allocation.getDonation().getUnit(),
                allocation.getStatus(),
                allocation.getCreatedAt(),
                allocation.getUpdatedAt()
        );
    }
}
