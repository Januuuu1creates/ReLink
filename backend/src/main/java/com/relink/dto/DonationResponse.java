package com.relink.dto;

import com.relink.model.Donation;
import com.relink.model.DonationCategory;
import com.relink.model.DonationCondition;
import com.relink.model.DonationStatus;

import java.time.LocalDateTime;

/**
 * Safe public representation of a donation listing.
 * Exposes only non-sensitive donor fields (donorId and donorName).
 */
public record DonationResponse(
        Long id,
        String title,
        String description,
        DonationCategory category,
        Integer quantity,
        String unit,
        DonationCondition condition,
        String pickupAddress,
        String city,
        String postalCode,
        DonationStatus status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        Long donorId,
        String donorName
) {

    /**
     * Maps a persisted {@link Donation} entity to a {@link DonationResponse}.
     *
     * @param donation persisted donation entity
     * @return safe response DTO
     */
    public static DonationResponse from(Donation donation) {
        return new DonationResponse(
                donation.getId(),
                donation.getTitle(),
                donation.getDescription(),
                donation.getCategory(),
                donation.getQuantity(),
                donation.getUnit(),
                donation.getCondition(),
                donation.getPickupAddress(),
                donation.getCity(),
                donation.getPostalCode(),
                donation.getStatus(),
                donation.getCreatedAt(),
                donation.getUpdatedAt(),
                donation.getDonor().getId(),
                donation.getDonor().getFullName()
        );
    }
}
