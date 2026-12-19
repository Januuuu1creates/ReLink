package com.relink.controller;

import com.relink.dto.MatchRecommendation;
import com.relink.service.MatchingService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST controller for smart donation-to-request matching recommendations.
 */
@RestController
@RequestMapping("/api/matches")
public class MatchingController {

    private final MatchingService matchingService;

    public MatchingController(MatchingService matchingService) {
        this.matchingService = matchingService;
    }

    /**
     * Returns relevant match recommendations for the authenticated DONOR, NGO, or ADMIN.
     */
    @GetMapping
    @PreAuthorize("hasAnyRole('DONOR', 'NGO', 'ADMIN')")
    public ResponseEntity<List<MatchRecommendation>> getMyMatches(Authentication authentication) {
        return ResponseEntity.ok(matchingService.getMatchesForAuthenticatedUser(authentication.getName()));
    }

    /**
     * Finds compatible OPEN NGO requests for a specific donation (owning DONOR or ADMIN).
     */
    @GetMapping("/donation/{donationId}")
    @PreAuthorize("hasAnyRole('DONOR', 'ADMIN')")
    public ResponseEntity<List<MatchRecommendation>> getMatchesForDonation(
            @PathVariable Long donationId,
            Authentication authentication
    ) {
        return ResponseEntity.ok(matchingService.getMatchesForDonation(donationId, authentication.getName()));
    }

    /**
     * Finds compatible AVAILABLE donations for a specific NGO request (owning NGO or ADMIN).
     */
    @GetMapping("/request/{requestId}")
    @PreAuthorize("hasAnyRole('NGO', 'ADMIN')")
    public ResponseEntity<List<MatchRecommendation>> getMatchesForRequest(
            @PathVariable Long requestId,
            Authentication authentication
    ) {
        return ResponseEntity.ok(matchingService.getMatchesForRequest(requestId, authentication.getName()));
    }
}
