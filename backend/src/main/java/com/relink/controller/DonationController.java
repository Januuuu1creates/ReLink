package com.relink.controller;

import com.relink.dto.CreateDonationRequest;
import com.relink.dto.DonationResponse;
import com.relink.dto.UpdateDonationStatusRequest;
import com.relink.model.DonationCategory;
import com.relink.service.DonationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST controller for managing and discovering resource donations.
 */
@RestController
@RequestMapping("/api/donations")
public class DonationController {

    private final DonationService donationService;

    public DonationController(DonationService donationService) {
        this.donationService = donationService;
    }

    /**
     * Creates a new donation listing for the authenticated DONOR or ADMIN.
     */
    @PostMapping
    @PreAuthorize("hasAnyRole('DONOR', 'ADMIN')")
    public ResponseEntity<DonationResponse> createDonation(
            @Valid @RequestBody CreateDonationRequest request,
            Authentication authentication
    ) {
        DonationResponse created = donationService.createDonation(request, authentication.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /**
     * Lists available donations, with optional category and city filters.
     */
    @GetMapping
    public ResponseEntity<List<DonationResponse>> getAvailableDonations(
            @RequestParam(required = false) DonationCategory category,
            @RequestParam(required = false) String city
    ) {
        return ResponseEntity.ok(donationService.getAvailableDonations(category, city));
    }

    /**
     * Lists donations created by the currently authenticated donor.
     */
    @GetMapping("/my")
    public ResponseEntity<List<DonationResponse>> getMyDonations(Authentication authentication) {
        return ResponseEntity.ok(donationService.getMyDonations(authentication.getName()));
    }

    /**
     * Retrieves details of a single donation by its ID.
     */
    @GetMapping("/{id}")
    public ResponseEntity<DonationResponse> getDonationById(@PathVariable Long id) {
        return ResponseEntity.ok(donationService.getDonationById(id));
    }

    /**
     * Updates the status of a donation (allowed for the owning donor or an ADMIN).
     */
    @PatchMapping("/{id}/status")
    public ResponseEntity<DonationResponse> updateDonationStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateDonationStatusRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(donationService.updateDonationStatus(id, request, authentication.getName()));
    }
}
