package com.relink.dto;

import com.relink.model.DonationCategory;
import com.relink.model.RequestStatus;
import com.relink.model.RequestUrgency;
import com.relink.model.ResourceRequest;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Safe public representation of an NGO resource request.
 * Exposes only non-sensitive NGO details (ngoId and ngoName).
 */
public record ResourceRequestResponse(
        Long id,
        String title,
        String description,
        DonationCategory category,
        Integer quantity,
        String unit,
        RequestUrgency urgency,
        LocalDate neededBy,
        String deliveryAddress,
        String city,
        String postalCode,
        RequestStatus status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        Long ngoId,
        String ngoName
) {

    /**
     * Maps a persisted {@link ResourceRequest} entity to a {@link ResourceRequestResponse}.
     *
     * @param request persisted resource request entity
     * @return safe response DTO
     */
    public static ResourceRequestResponse from(ResourceRequest request) {
        return new ResourceRequestResponse(
                request.getId(),
                request.getTitle(),
                request.getDescription(),
                request.getCategory(),
                request.getQuantity(),
                request.getUnit(),
                request.getUrgency(),
                request.getNeededBy(),
                request.getDeliveryAddress(),
                request.getCity(),
                request.getPostalCode(),
                request.getStatus(),
                request.getCreatedAt(),
                request.getUpdatedAt(),
                request.getNgo().getId(),
                request.getNgo().getFullName()
        );
    }
}
