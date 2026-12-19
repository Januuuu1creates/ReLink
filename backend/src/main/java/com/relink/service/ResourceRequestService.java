package com.relink.service;

import com.relink.dto.CreateResourceRequest;
import com.relink.dto.ResourceRequestResponse;
import com.relink.exception.InvalidRequestStateException;
import com.relink.exception.ResourceRequestNotFoundException;
import com.relink.exception.UnauthorizedRequestActionException;
import com.relink.model.DonationCategory;
import com.relink.model.RequestStatus;
import com.relink.model.RequestUrgency;
import com.relink.model.ResourceRequest;
import com.relink.model.User;
import com.relink.model.UserRole;
import com.relink.repository.ResourceRequestRepository;
import com.relink.repository.UserRepository;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

/**
 * Business logic for publishing, discovering, and managing NGO resource requests.
 */
@Service
public class ResourceRequestService {

    private final ResourceRequestRepository resourceRequestRepository;
    private final UserRepository userRepository;

    public ResourceRequestService(
            ResourceRequestRepository resourceRequestRepository,
            UserRepository userRepository
    ) {
        this.resourceRequestRepository = resourceRequestRepository;
        this.userRepository = userRepository;
    }

    /**
     * Publishes a new resource request owned by the authenticated NGO or ADMIN.
     */
    @Transactional
    public ResourceRequestResponse createRequest(CreateResourceRequest request, String authenticatedEmail) {
        User ngo = loadUserByEmail(authenticatedEmail);
        if (ngo.getRole() != UserRole.NGO && ngo.getRole() != UserRole.ADMIN) {
            throw new UnauthorizedRequestActionException("Only NGO or ADMIN accounts can create resource requests.");
        }

        ResourceRequest resourceRequest = new ResourceRequest(
                request.title().trim(),
                request.description().trim(),
                request.category(),
                request.quantity(),
                request.unit().trim(),
                request.urgency(),
                request.neededBy(),
                request.deliveryAddress().trim(),
                request.city().trim(),
                request.postalCode().trim(),
                ngo
        );

        ResourceRequest saved = resourceRequestRepository.save(resourceRequest);
        return ResourceRequestResponse.from(saved);
    }

    /**
     * Discovers open resource requests with optional category, city, and urgency filters.
     */
    @Transactional(readOnly = true)
    public List<ResourceRequestResponse> getOpenRequests(
            DonationCategory category,
            String city,
            RequestUrgency urgency
    ) {
        String normalizedCity = (city != null && !city.isBlank()) ? city.trim() : null;
        return resourceRequestRepository.findFilteredRequests(
                        RequestStatus.OPEN,
                        category,
                        normalizedCity,
                        urgency
                )
                .stream()
                .map(ResourceRequestResponse::from)
                .toList();
    }

    /**
     * Retrieves a single resource request by its ID.
     */
    @Transactional(readOnly = true)
    public ResourceRequestResponse getRequestById(Long id) {
        ResourceRequest request = resourceRequestRepository.findById(id)
                .orElseThrow(() -> new ResourceRequestNotFoundException(id));
        return ResourceRequestResponse.from(request);
    }

    /**
     * Lists all resource requests created by the authenticated NGO.
     */
    @Transactional(readOnly = true)
    public List<ResourceRequestResponse> getMyRequests(String authenticatedEmail) {
        User ngo = loadUserByEmail(authenticatedEmail);
        return resourceRequestRepository.findByNgoIdOrderByCreatedAtDesc(ngo.getId())
                .stream()
                .map(ResourceRequestResponse::from)
                .toList();
    }

    /**
     * Cancels an OPEN resource request. Only the owning NGO or an ADMIN can cancel it.
     */
    @Transactional
    public ResourceRequestResponse cancelRequest(Long id, String authenticatedEmail) {
        ResourceRequest resourceRequest = resourceRequestRepository.findById(id)
                .orElseThrow(() -> new ResourceRequestNotFoundException(id));
        User currentUser = loadUserByEmail(authenticatedEmail);

        boolean isAdmin = currentUser.getRole() == UserRole.ADMIN;
        boolean isOwner = resourceRequest.getNgo().getId().equals(currentUser.getId());
        if (!isAdmin && !isOwner) {
            throw new UnauthorizedRequestActionException("You can only cancel your own resource requests.");
        }

        if (resourceRequest.getStatus() != RequestStatus.OPEN) {
            throw new InvalidRequestStateException("Only OPEN resource requests can be cancelled.");
        }

        resourceRequest.setStatus(RequestStatus.CANCELLED);
        ResourceRequest updated = resourceRequestRepository.save(resourceRequest);
        return ResourceRequestResponse.from(updated);
    }

    private User loadUserByEmail(String email) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        return userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new UsernameNotFoundException("User not found with email: " + normalizedEmail));
    }
}
