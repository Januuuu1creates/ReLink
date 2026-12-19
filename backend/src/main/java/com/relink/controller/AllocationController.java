package com.relink.controller;

import com.relink.dto.AllocationResponse;
import com.relink.dto.CreateAllocationRequest;
import com.relink.dto.UpdateAllocationStatusRequest;
import com.relink.service.AllocationService;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST controller for donation-to-request allocation workflows.
 */
@RestController
@RequestMapping("/api/allocations")
public class AllocationController {

    private final AllocationService allocationService;

    public AllocationController(AllocationService allocationService) {
        this.allocationService = allocationService;
    }

    /**
     * Requests a new allocation from an available donation for an NGO's resource request.
     */
    @PostMapping
    @PreAuthorize("hasAnyRole('NGO', 'ADMIN')")
    public ResponseEntity<AllocationResponse> createAllocation(
            @Valid @RequestBody CreateAllocationRequest request,
            Authentication authentication
    ) {
        AllocationResponse created = allocationService.createAllocation(request, authentication.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /**
     * Lists allocations relevant to the authenticated DONOR or NGO (all for ADMIN).
     */
    @GetMapping("/my")
    @PreAuthorize("hasAnyRole('DONOR', 'NGO', 'ADMIN')")
    public ResponseEntity<List<AllocationResponse>> getMyAllocations(Authentication authentication) {
        return ResponseEntity.ok(allocationService.getMyAllocations(authentication.getName()));
    }

    /**
     * Retrieves details of a specific allocation for the owning DONOR, owning NGO, or ADMIN.
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('DONOR', 'NGO', 'ADMIN')")
    public ResponseEntity<AllocationResponse> getAllocationById(
            @PathVariable Long id,
            Authentication authentication
    ) {
        return ResponseEntity.ok(allocationService.getAllocationById(id, authentication.getName()));
    }

    /**
     * Accepts a PENDING allocation (owning DONOR or ADMIN only) and updates quantities atomically.
     */
    @PatchMapping("/{id}/accept")
    @PreAuthorize("hasAnyRole('DONOR', 'ADMIN')")
    public ResponseEntity<AllocationResponse> acceptAllocation(
            @PathVariable Long id,
            Authentication authentication
    ) {
        return ResponseEntity.ok(allocationService.acceptAllocation(id, authentication.getName()));
    }

    /**
     * Rejects a PENDING allocation (owning DONOR or ADMIN only) without modifying quantities.
     */
    @PatchMapping("/{id}/reject")
    @PreAuthorize("hasAnyRole('DONOR', 'ADMIN')")
    public ResponseEntity<AllocationResponse> rejectAllocation(
            @PathVariable Long id,
            Authentication authentication
    ) {
        return ResponseEntity.ok(allocationService.rejectAllocation(id, authentication.getName()));
    }

    /**
     * Advances or cancels an allocation along allowed lifecycle transitions.
     */
    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('DONOR', 'NGO', 'ADMIN')")
    public ResponseEntity<AllocationResponse> updateAllocationStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateAllocationStatusRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                allocationService.updateAllocationStatus(id, request, authentication.getName())
        );
    }
}
