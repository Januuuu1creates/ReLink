package com.relink.service;

import com.relink.dto.AllocationResponse;
import com.relink.dto.CreateAllocationRequest;
import com.relink.dto.UpdateAllocationStatusRequest;
import com.relink.exception.AllocationNotFoundException;
import com.relink.exception.DonationNotFoundException;
import com.relink.exception.DuplicateAllocationException;
import com.relink.exception.InvalidAllocationStateException;
import com.relink.exception.ResourceRequestNotFoundException;
import com.relink.exception.UnauthorizedAllocationActionException;
import com.relink.model.AllocationStatus;
import com.relink.model.Donation;
import com.relink.model.DonationAllocation;
import com.relink.model.DonationStatus;
import com.relink.model.RequestStatus;
import com.relink.model.ResourceRequest;
import com.relink.model.User;
import com.relink.model.UserRole;
import com.relink.repository.DonationAllocationRepository;
import com.relink.repository.DonationRepository;
import com.relink.repository.ResourceRequestRepository;
import com.relink.repository.UserRepository;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Concurrency-safe service for creating, accepting, rejecting, and tracking donation allocations.
 *
 * <p>Quantity semantics:
 * <ul>
 *   <li>{@code Donation.quantity} stores remaining available units.</li>
 *   <li>{@code ResourceRequest.quantity} stores remaining outstanding units needed.</li>
 *   <li>Quantities are decremented only upon {@code ACCEPTED} and restored if an accepted
 *       (or pickup-scheduled) allocation is later {@code CANCELLED}.</li>
 * </ul>
 *
 * <p>Deadlock prevention: pessimistic write locks are always acquired in the strict global order
 * {@code DonationAllocation -> Donation -> ResourceRequest}.
 */
@Service
public class AllocationService {

    private static final Set<AllocationStatus> ACTIVE_ALLOCATION_STATUSES = EnumSet.of(
            AllocationStatus.PENDING,
            AllocationStatus.ACCEPTED,
            AllocationStatus.PICKUP_SCHEDULED,
            AllocationStatus.IN_TRANSIT,
            AllocationStatus.DELIVERED
    );

    private final DonationAllocationRepository allocationRepository;
    private final DonationRepository donationRepository;
    private final ResourceRequestRepository resourceRequestRepository;
    private final UserRepository userRepository;

    public AllocationService(
            DonationAllocationRepository allocationRepository,
            DonationRepository donationRepository,
            ResourceRequestRepository resourceRequestRepository,
            UserRepository userRepository
    ) {
        this.allocationRepository = allocationRepository;
        this.donationRepository = donationRepository;
        this.resourceRequestRepository = resourceRequestRepository;
        this.userRepository = userRepository;
    }

    /**
     * Creates a PENDING allocation request from an AVAILABLE donation to an OPEN/PARTIALLY_FULFILLED request.
     * Accessible to NGO (owning the request) and ADMIN.
     */
    @Transactional
    public AllocationResponse createAllocation(CreateAllocationRequest request, String authenticatedEmail) {
        User currentUser = loadUserByEmail(authenticatedEmail);
        if (currentUser.getRole() != UserRole.NGO && currentUser.getRole() != UserRole.ADMIN) {
            throw new UnauthorizedAllocationActionException("Only NGO or ADMIN accounts can create allocations.");
        }

        // Lock in consistent order: Donation -> ResourceRequest
        Donation donation = donationRepository.findByIdForUpdate(request.donationId())
                .orElseThrow(() -> new DonationNotFoundException(request.donationId()));
        ResourceRequest resourceRequest = resourceRequestRepository.findByIdForUpdate(request.requestId())
                .orElseThrow(() -> new ResourceRequestNotFoundException(request.requestId()));

        boolean isAdmin = currentUser.getRole() == UserRole.ADMIN;
        if (!isAdmin && !resourceRequest.getNgo().getId().equals(currentUser.getId())) {
            throw new UnauthorizedAllocationActionException(
                    "NGOs can only create allocations for their own resource requests."
            );
        }

        validateAllocationEligibility(donation, resourceRequest, request.allocatedQuantity());

        if (allocationRepository.existsByDonationIdAndResourceRequestIdAndStatusIn(
                donation.getId(), resourceRequest.getId(), ACTIVE_ALLOCATION_STATUSES)) {
            throw new DuplicateAllocationException(
                    "An active allocation already exists for this donation and resource request."
            );
        }

        DonationAllocation allocation = new DonationAllocation(
                donation,
                resourceRequest,
                donation.getDonor(),
                resourceRequest.getNgo(),
                request.allocatedQuantity()
        );

        DonationAllocation saved = allocationRepository.save(allocation);
        return AllocationResponse.from(saved);
    }

    /**
     * Lists allocations relevant to the authenticated DONOR or NGO, or all for ADMIN.
     */
    @Transactional(readOnly = true)
    public List<AllocationResponse> getMyAllocations(String authenticatedEmail) {
        User currentUser = loadUserByEmail(authenticatedEmail);
        List<DonationAllocation> allocations = switch (currentUser.getRole()) {
            case DONOR -> allocationRepository.findByDonorIdOrderByCreatedAtDesc(currentUser.getId());
            case NGO -> allocationRepository.findByNgoIdOrderByCreatedAtDesc(currentUser.getId());
            case ADMIN -> allocationRepository.findAllByOrderByCreatedAtDesc();
            default -> throw new UnauthorizedAllocationActionException(
                    "Volunteers cannot access donation allocations."
            );
        };
        return allocations.stream().map(AllocationResponse::from).toList();
    }

    /**
     * Retrieves a single allocation if the authenticated user is the owning DONOR, owning NGO, or ADMIN.
     */
    @Transactional(readOnly = true)
    public AllocationResponse getAllocationById(Long id, String authenticatedEmail) {
        DonationAllocation allocation = allocationRepository.findById(id)
                .orElseThrow(() -> new AllocationNotFoundException(id));
        User currentUser = loadUserByEmail(authenticatedEmail);

        if (!canViewAllocation(allocation, currentUser)) {
            throw new UnauthorizedAllocationActionException("You are not authorized to view this allocation.");
        }
        return AllocationResponse.from(allocation);
    }

    /**
     * Accepts a PENDING allocation. Only the owning DONOR or ADMIN may accept.
     * Revalidates and decrements Donation and ResourceRequest quantities under pessimistic locks.
     */
    @Transactional
    public AllocationResponse acceptAllocation(Long id, String authenticatedEmail) {
        DonationAllocation allocation = allocationRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new AllocationNotFoundException(id));
        User currentUser = loadUserByEmail(authenticatedEmail);

        boolean isAdmin = currentUser.getRole() == UserRole.ADMIN;
        boolean isDonorOwner = allocation.getDonor().getId().equals(currentUser.getId());
        if (!isAdmin && !isDonorOwner) {
            throw new UnauthorizedAllocationActionException(
                    "Only the donation owner or an ADMIN can accept this allocation."
            );
        }

        if (allocation.getStatus() != AllocationStatus.PENDING) {
            throw new InvalidAllocationStateException(
                    "Only PENDING allocations can be accepted. Current status: " + allocation.getStatus()
            );
        }

        // Lock in strict order: Donation -> ResourceRequest
        Donation donation = donationRepository.findByIdForUpdate(allocation.getDonation().getId())
                .orElseThrow(() -> new DonationNotFoundException(allocation.getDonation().getId()));
        ResourceRequest resourceRequest = resourceRequestRepository
                .findByIdForUpdate(allocation.getResourceRequest().getId())
                .orElseThrow(() -> new ResourceRequestNotFoundException(allocation.getResourceRequest().getId()));

        int allocatedQty = allocation.getAllocatedQuantity();
        if (donation.getStatus() != DonationStatus.AVAILABLE || donation.getQuantity() < allocatedQty) {
            throw new DuplicateAllocationException(
                    "Insufficient available donation quantity to accept this allocation."
            );
        }
        if ((resourceRequest.getStatus() != RequestStatus.OPEN
                && resourceRequest.getStatus() != RequestStatus.PARTIALLY_FULFILLED)
                || resourceRequest.getQuantity() < allocatedQty) {
            throw new DuplicateAllocationException(
                    "Insufficient outstanding request quantity to accept this allocation."
            );
        }

        int remainingDonationQty = donation.getQuantity() - allocatedQty;
        donation.setQuantity(remainingDonationQty);
        if (remainingDonationQty == 0) {
            donation.setStatus(DonationStatus.RESERVED);
        }

        int remainingRequestQty = resourceRequest.getQuantity() - allocatedQty;
        resourceRequest.setQuantity(remainingRequestQty);
        resourceRequest.setStatus(remainingRequestQty == 0
                ? RequestStatus.FULFILLED
                : RequestStatus.PARTIALLY_FULFILLED);

        allocation.setStatus(AllocationStatus.ACCEPTED);

        donationRepository.save(donation);
        resourceRequestRepository.save(resourceRequest);
        DonationAllocation saved = allocationRepository.save(allocation);
        return AllocationResponse.from(saved);
    }

    /**
     * Rejects a PENDING allocation without modifying donation or request quantities.
     * Only the owning DONOR or ADMIN may reject.
     */
    @Transactional
    public AllocationResponse rejectAllocation(Long id, String authenticatedEmail) {
        DonationAllocation allocation = allocationRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new AllocationNotFoundException(id));
        User currentUser = loadUserByEmail(authenticatedEmail);

        boolean isAdmin = currentUser.getRole() == UserRole.ADMIN;
        boolean isDonorOwner = allocation.getDonor().getId().equals(currentUser.getId());
        if (!isAdmin && !isDonorOwner) {
            throw new UnauthorizedAllocationActionException(
                    "Only the donation owner or an ADMIN can reject this allocation."
            );
        }

        if (allocation.getStatus() != AllocationStatus.PENDING) {
            throw new InvalidAllocationStateException(
                    "Only PENDING allocations can be rejected. Current status: " + allocation.getStatus()
            );
        }

        allocation.setStatus(AllocationStatus.REJECTED);
        DonationAllocation saved = allocationRepository.save(allocation);
        return AllocationResponse.from(saved);
    }

    /**
     * Transitions an allocation along allowed lifecycle states.
     * Prevents bypassing acceptance (e.g. PENDING -> PICKUP_SCHEDULED/IN_TRANSIT/DELIVERED).
     */
    @Transactional
    public AllocationResponse updateAllocationStatus(
            Long id,
            UpdateAllocationStatusRequest request,
            String authenticatedEmail
    ) {
        DonationAllocation allocation = allocationRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new AllocationNotFoundException(id));
        User currentUser = loadUserByEmail(authenticatedEmail);

        if (!canViewAllocation(allocation, currentUser)) {
            throw new UnauthorizedAllocationActionException("You are not authorized to update this allocation.");
        }

        AllocationStatus currentStatus = allocation.getStatus();
        AllocationStatus targetStatus = request.status();

        if (!isAllowedTransition(currentStatus, targetStatus)) {
            throw new InvalidAllocationStateException(
                    "Invalid allocation status transition from " + currentStatus + " to " + targetStatus
            );
        }

        // Only owning NGO or ADMIN can cancel a PENDING allocation (donor should use /reject)
        if (currentStatus == AllocationStatus.PENDING && targetStatus == AllocationStatus.CANCELLED) {
            boolean isAdmin = currentUser.getRole() == UserRole.ADMIN;
            boolean isNgoOwner = allocation.getNgo().getId().equals(currentUser.getId());
            if (!isAdmin && !isNgoOwner) {
                throw new UnauthorizedAllocationActionException(
                        "Only the requesting NGO or ADMIN can cancel a PENDING allocation."
                );
            }
        }

        // Restore quantities if cancelling an already-accepted allocation
        if (targetStatus == AllocationStatus.CANCELLED
                && (currentStatus == AllocationStatus.ACCEPTED || currentStatus == AllocationStatus.PICKUP_SCHEDULED)) {
            restoreQuantitiesOnCancel(allocation);
        }

        if (targetStatus == AllocationStatus.DELIVERED) {
            markDonationDeliveredIfExhausted(allocation);
        }

        allocation.setStatus(targetStatus);
        DonationAllocation saved = allocationRepository.save(allocation);
        return AllocationResponse.from(saved);
    }

    private void validateAllocationEligibility(
            Donation donation,
            ResourceRequest resourceRequest,
            Integer allocatedQuantity
    ) {
        if (donation.getStatus() != DonationStatus.AVAILABLE) {
            throw new InvalidAllocationStateException("Donation must be AVAILABLE to create an allocation.");
        }
        if (resourceRequest.getStatus() != RequestStatus.OPEN
                && resourceRequest.getStatus() != RequestStatus.PARTIALLY_FULFILLED) {
            throw new InvalidAllocationStateException(
                    "Resource request must be OPEN or PARTIALLY_FULFILLED to create an allocation."
            );
        }
        if (donation.getCategory() != resourceRequest.getCategory()) {
            throw new InvalidAllocationStateException(
                    "Donation category (" + donation.getCategory() + ") does not match request category ("
                            + resourceRequest.getCategory() + ")."
            );
        }
        if (!unitsMatch(donation.getUnit(), resourceRequest.getUnit())) {
            throw new InvalidAllocationStateException(
                    "Donation unit (" + donation.getUnit() + ") is incompatible with request unit ("
                            + resourceRequest.getUnit() + ")."
            );
        }
        if (allocatedQuantity == null || allocatedQuantity <= 0) {
            throw new InvalidAllocationStateException("Allocated quantity must be greater than zero.");
        }
        if (allocatedQuantity > donation.getQuantity()) {
            throw new InvalidAllocationStateException(
                    "Allocated quantity (" + allocatedQuantity + ") exceeds available donation quantity ("
                            + donation.getQuantity() + ")."
            );
        }
        if (allocatedQuantity > resourceRequest.getQuantity()) {
            throw new InvalidAllocationStateException(
                    "Allocated quantity (" + allocatedQuantity + ") exceeds outstanding request quantity ("
                            + resourceRequest.getQuantity() + ")."
            );
        }
    }

    private void restoreQuantitiesOnCancel(DonationAllocation allocation) {
        Donation donation = donationRepository.findByIdForUpdate(allocation.getDonation().getId())
                .orElseThrow(() -> new DonationNotFoundException(allocation.getDonation().getId()));
        ResourceRequest resourceRequest = resourceRequestRepository
                .findByIdForUpdate(allocation.getResourceRequest().getId())
                .orElseThrow(() -> new ResourceRequestNotFoundException(allocation.getResourceRequest().getId()));

        int restored = allocation.getAllocatedQuantity();
        donation.setQuantity(donation.getQuantity() + restored);
        if (donation.getStatus() == DonationStatus.RESERVED && donation.getQuantity() > 0) {
            donation.setStatus(DonationStatus.AVAILABLE);
        }

        resourceRequest.setQuantity(resourceRequest.getQuantity() + restored);
        if (resourceRequest.getStatus() == RequestStatus.FULFILLED) {
            resourceRequest.setStatus(RequestStatus.PARTIALLY_FULFILLED);
        }

        donationRepository.save(donation);
        resourceRequestRepository.save(resourceRequest);
    }

    private void markDonationDeliveredIfExhausted(DonationAllocation allocation) {
        Donation donation = donationRepository.findByIdForUpdate(allocation.getDonation().getId())
                .orElseThrow(() -> new DonationNotFoundException(allocation.getDonation().getId()));
        if (donation.getQuantity() == 0 && donation.getStatus() == DonationStatus.RESERVED) {
            donation.setStatus(DonationStatus.DONATED);
            donationRepository.save(donation);
        }
    }

    private boolean isAllowedTransition(AllocationStatus current, AllocationStatus target) {
        return switch (current) {
            case PENDING -> target == AllocationStatus.CANCELLED;
            case ACCEPTED -> target == AllocationStatus.PICKUP_SCHEDULED || target == AllocationStatus.CANCELLED;
            case PICKUP_SCHEDULED -> target == AllocationStatus.IN_TRANSIT || target == AllocationStatus.CANCELLED;
            case IN_TRANSIT -> target == AllocationStatus.DELIVERED;
            case REJECTED, DELIVERED, CANCELLED -> false;
        };
    }

    private boolean unitsMatch(String donationUnit, String requestUnit) {
        return donationUnit != null && requestUnit != null
                && donationUnit.trim().equalsIgnoreCase(requestUnit.trim());
    }

    private boolean canViewAllocation(DonationAllocation allocation, User user) {
        if (user.getRole() == UserRole.ADMIN) {
            return true;
        }
        if (user.getRole() == UserRole.DONOR) {
            return allocation.getDonor().getId().equals(user.getId());
        }
        if (user.getRole() == UserRole.NGO) {
            return allocation.getNgo().getId().equals(user.getId());
        }
        return false;
    }

    private User loadUserByEmail(String email) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        return userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new UsernameNotFoundException("User not found with email: " + normalizedEmail));
    }
}
