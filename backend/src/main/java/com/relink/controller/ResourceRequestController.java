package com.relink.controller;

import com.relink.dto.CreateResourceRequest;
import com.relink.dto.ResourceRequestResponse;
import com.relink.model.DonationCategory;
import com.relink.model.RequestUrgency;
import com.relink.service.ResourceRequestService;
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
 * REST controller for publishing and discovering NGO resource requests.
 */
@RestController
@RequestMapping("/api/requests")
public class ResourceRequestController {

    private final ResourceRequestService resourceRequestService;

    public ResourceRequestController(ResourceRequestService resourceRequestService) {
        this.resourceRequestService = resourceRequestService;
    }

    /**
     * Publishes a new resource request for the authenticated NGO or ADMIN.
     */
    @PostMapping
    @PreAuthorize("hasAnyRole('NGO', 'ADMIN')")
    public ResponseEntity<ResourceRequestResponse> createRequest(
            @Valid @RequestBody CreateResourceRequest request,
            Authentication authentication
    ) {
        ResourceRequestResponse created = resourceRequestService.createRequest(request, authentication.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /**
     * Discovers open resource requests with optional category, city, and urgency filters.
     */
    @GetMapping
    public ResponseEntity<List<ResourceRequestResponse>> getOpenRequests(
            @RequestParam(required = false) DonationCategory category,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) RequestUrgency urgency
    ) {
        return ResponseEntity.ok(resourceRequestService.getOpenRequests(category, city, urgency));
    }

    /**
     * Lists resource requests created by the currently authenticated NGO.
     */
    @GetMapping("/my")
    public ResponseEntity<List<ResourceRequestResponse>> getMyRequests(Authentication authentication) {
        return ResponseEntity.ok(resourceRequestService.getMyRequests(authentication.getName()));
    }

    /**
     * Retrieves details of a single resource request by its ID.
     */
    @GetMapping("/{id}")
    public ResponseEntity<ResourceRequestResponse> getRequestById(@PathVariable Long id) {
        return ResponseEntity.ok(resourceRequestService.getRequestById(id));
    }

    /**
     * Cancels an open resource request (allowed for the owning NGO or an ADMIN).
     */
    @PatchMapping("/{id}/cancel")
    public ResponseEntity<ResourceRequestResponse> cancelRequest(
            @PathVariable Long id,
            Authentication authentication
    ) {
        return ResponseEntity.ok(resourceRequestService.cancelRequest(id, authentication.getName()));
    }
}
