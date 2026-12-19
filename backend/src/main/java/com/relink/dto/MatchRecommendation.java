package com.relink.dto;

import com.relink.model.RequestUrgency;

import java.util.List;

/**
 * Explainable recommendation pairing an available donation with an open NGO resource request.
 * Exposes no sensitive user credentials or personal contact details.
 */
public record MatchRecommendation(
        Long donationId,
        String donationTitle,
        Long requestId,
        String requestTitle,
        Integer donationQuantity,
        Integer requestedQuantity,
        Integer suggestedFulfillableQuantity,
        int matchScore,
        List<String> matchingReasons,
        String donationCity,
        String requestCity,
        RequestUrgency urgency
) {
}
