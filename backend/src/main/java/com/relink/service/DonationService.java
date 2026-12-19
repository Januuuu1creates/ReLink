package com.relink.service;

import com.relink.dto.CreateDonationRequest;
import com.relink.dto.DonationResponse;
import com.relink.dto.UpdateDonationStatusRequest;
import com.relink.exception.DonationNotFoundException;
import com.relink.exception.UnauthorizedDonationActionException;
import com.relink.model.Donation;
import com.relink.model.DonationCategory;
import com.relink.model.DonationStatus;
import com.relink.model.User;
import com.relink.model.UserRole;
import com.relink.repository.DonationRepository;
import com.relink.repository.UserRepository;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

/**
 * Business logic for creating, discovering, and managing resource donations.
 */
@Service
public class DonationService {

    private final DonationRepository donationRepository;
    private final UserRepository userRepository;

    public DonationService(DonationRepository donationRepository, UserRepository userRepository) {
        this.donationRepository = donationRepository;
        this.userRepository = userRepository;
    }

    /**
     * Creates a new donation owned by the authenticated donor or admin.
     *
     * @param request            validated donation payload
     * @param authenticatedEmail email extracted from the JWT principal
     * @return created donation response
     */
    @Transactional
    public DonationResponse createDonation(CreateDonationRequest request, String authenticatedEmail) {
        User donor = loadUserByEmail(authenticatedEmail);
        if (donor.getRole() != UserRole.DONOR && donor.getRole() != UserRole.ADMIN) {
            throw new UnauthorizedDonationActionException("Only DONOR or ADMIN accounts can create donations.");
        }

        Donation donation = new Donation(
                request.title().trim(),
                request.description().trim(),
                request.category(),
                request.quantity(),
                request.unit().trim(),
                request.condition(),
                request.pickupAddress().trim(),
                request.city().trim(),
                request.postalCode().trim(),
                donor
        );

        Donation saved = donationRepository.save(donation);
        return DonationResponse.from(saved);
    }

    /**
     * Lists available donations, optionally filtered by category and/or city.
     *
     * @param category optional category filter
     * @param city     optional city filter (case-insensitive)
     * @return list of available donations ordered newest first
     */
    @Transactional(readOnly = true)
    public List<DonationResponse> getAvailableDonations(DonationCategory category, String city) {
        String normalizedCity = (city != null && !city.isBlank()) ? city.trim() : null;
        List<Donation> donations;

        if (category != null && normalizedCity != null) {
            donations = donationRepository.findByStatusAndCategoryAndCityIgnoreCaseOrderByCreatedAtDesc(
                    DonationStatus.AVAILABLE, category, normalizedCity
            );
        } else if (category != null) {
            donations = donationRepository.findByStatusAndCategoryOrderByCreatedAtDesc(
                    DonationStatus.AVAILABLE, category
            );
        } else if (normalizedCity != null) {
            donations = donationRepository.findByStatusAndCityIgnoreCaseOrderByCreatedAtDesc(
                    DonationStatus.AVAILABLE, normalizedCity
            );
        } else {
            donations = donationRepository.findByStatusOrderByCreatedAtDesc(DonationStatus.AVAILABLE);
        }

        return donations.stream().map(DonationResponse::from).toList();
    }

    /**
     * Retrieves details for a single donation by ID.
     *
     * @param id donation identifier
     * @return donation response
     */
    @Transactional(readOnly = true)
    public DonationResponse getDonationById(Long id) {
        Donation donation = donationRepository.findById(id)
                .orElseThrow(() -> new DonationNotFoundException(id));
        return DonationResponse.from(donation);
    }

    /**
     * Lists all donations created by the currently authenticated user.
     *
     * @param authenticatedEmail email extracted from the JWT principal
     * @return list of the user's donations ordered newest first
     */
    @Transactional(readOnly = true)
    public List<DonationResponse> getMyDonations(String authenticatedEmail) {
        User donor = loadUserByEmail(authenticatedEmail);
        return donationRepository.findByDonorIdOrderByCreatedAtDesc(donor.getId())
                .stream()
                .map(DonationResponse::from)
                .toList();
    }

    /**
     * Updates a donation's status. Only the owning donor or an ADMIN can perform this update.
     *
     * @param id                 donation identifier
     * @param request            new status payload
     * @param authenticatedEmail email extracted from the JWT principal
     * @return updated donation response
     */
    @Transactional
    public DonationResponse updateDonationStatus(
            Long id,
            UpdateDonationStatusRequest request,
            String authenticatedEmail
    ) {
        Donation donation = donationRepository.findById(id)
                .orElseThrow(() -> new DonationNotFoundException(id));
        User currentUser = loadUserByEmail(authenticatedEmail);

        boolean isAdmin = currentUser.getRole() == UserRole.ADMIN;
        boolean isOwner = donation.getDonor().getId().equals(currentUser.getId());
        if (!isAdmin && !isOwner) {
            throw new UnauthorizedDonationActionException("You can only update your own donations.");
        }

        donation.setStatus(request.status());
        Donation updated = donationRepository.save(donation);
        return DonationResponse.from(updated);
    }

    private User loadUserByEmail(String email) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        return userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new UsernameNotFoundException("User not found with email: " + normalizedEmail));
    }
}
