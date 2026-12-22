
package com.relink.service;

import com.relink.dto.MatchRecommendation;
import com.relink.exception.DonationNotFoundException;
import com.relink.exception.ResourceRequestNotFoundException;
import com.relink.exception.UnauthorizedDonationActionException;
import com.relink.exception.UnauthorizedRequestActionException;
import com.relink.model.Donation;
import com.relink.model.DonationCategory;
import com.relink.model.DonationStatus;
import com.relink.model.RequestStatus;
import com.relink.model.RequestUrgency;
import com.relink.model.ResourceRequest;
import com.relink.model.User;
import com.relink.model.UserRole;
import com.relink.repository.DonationRepository;
import com.relink.repository.ResourceRequestRepository;
import com.relink.repository.UserRepository;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class MatchingService {

    static final int CATEGORY_MAX_SCORE = 30;
    static final int LOCATION_MAX_SCORE = 25;
    static final int QUANTITY_MAX_SCORE = 20;
    static final int URGENCY_MAX_SCORE = 15;
    static final int WAITING_TIME_MAX_SCORE = 10;

    private static final List<RequestStatus> MATCHABLE_REQUEST_STATUSES =
            List.of(RequestStatus.OPEN, RequestStatus.PARTIALLY_FULFILLED);

    private final DonationRepository donationRepository;
    private final ResourceRequestRepository resourceRequestRepository;
    private final UserRepository userRepository;

    public MatchingService(
            DonationRepository donationRepository,
            ResourceRequestRepository resourceRequestRepository,
            UserRepository userRepository
    ) {
        this.donationRepository = donationRepository;
        this.resourceRequestRepository = resourceRequestRepository;
        this.userRepository = userRepository;
    }

    public List<MatchRecommendation> getMatchesForAuthenticatedUser(String authenticatedEmail) {
        User currentUser = loadUserByEmail(authenticatedEmail);
        LocalDateTime now = LocalDateTime.now();

        return switch (currentUser.getRole()) {
            case DONOR -> matchForDonor(currentUser.getId(), now);
            case NGO -> matchForNgo(currentUser.getId(), now);
            case ADMIN -> matchAll(now);
            default -> throw new UnauthorizedRequestActionException(
                    "Only DONOR, NGO, or ADMIN accounts can access matching recommendations."
            );
        };
    }

    public List<MatchRecommendation> getMatchesForDonation(
            Long donationId, String authenticatedEmail
    ) {
        Donation donation = donationRepository.findById(donationId)
                .orElseThrow(() -> new DonationNotFoundException(donationId));

        User currentUser = loadUserByEmail(authenticatedEmail);

        boolean isAdmin = currentUser.getRole() == UserRole.ADMIN;
        boolean isOwner = donation.getDonor().getId().equals(currentUser.getId());

        if (!isAdmin && !isOwner) {
            throw new UnauthorizedDonationActionException(
                    "You can only view matches for your own donations."
            );
        }

        if (donation.getStatus() != DonationStatus.AVAILABLE
                || donation.getQuantity() <= 0) {
            return List.of();
        }

        List<ResourceRequest> requests =
                resourceRequestRepository.findByStatusInAndCategoryOrderByCreatedAtAsc(
                        MATCHABLE_REQUEST_STATUSES, donation.getCategory()
                );

        LocalDateTime now = LocalDateTime.now();

        return requests.stream()
                .map(request -> evaluateMatch(donation, request, now))
                .flatMap(Optional::stream)
                .sorted(recommendationComparator())
                .toList();
    }

    public List<MatchRecommendation> getMatchesForRequest(
            Long requestId, String authenticatedEmail
    ) {
        ResourceRequest request = resourceRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceRequestNotFoundException(requestId));

        User currentUser = loadUserByEmail(authenticatedEmail);

        boolean isAdmin = currentUser.getRole() == UserRole.ADMIN;
        boolean isOwner = request.getNgo().getId().equals(currentUser.getId());

        if (!isAdmin && !isOwner) {
            throw new UnauthorizedRequestActionException(
                    "You can only view matches for your own resource requests."
            );
        }

        if (!isMatchableRequest(request) || request.getQuantity() == null
                || request.getQuantity() <= 0) {
            return List.of();
        }

        List<Donation> donations =
                donationRepository.findByStatusAndCategoryOrderByCreatedAtDesc(
                        DonationStatus.AVAILABLE, request.getCategory()
                );

        LocalDateTime now = LocalDateTime.now();

        return donations.stream()
                .map(donation -> evaluateMatch(donation, request, now))
                .flatMap(Optional::stream)
                .sorted(recommendationComparator())
                .toList();
    }

    Optional<MatchRecommendation> evaluateMatch(
            Donation donation,
            ResourceRequest request,
            LocalDateTime referenceNow
    ) {
        if (donation.getStatus() != DonationStatus.AVAILABLE
                || !isMatchableRequest(request)) {
            return Optional.empty();
        }

        if (donation.getQuantity() == null || donation.getQuantity() <= 0
                || request.getQuantity() == null || request.getQuantity() <= 0) {
            return Optional.empty();
        }

        if (donation.getCategory() != request.getCategory()) {
            return Optional.empty();
        }

        if (!unitsMatch(donation.getUnit(), request.getUnit())) {
            return Optional.empty();
        }

        List<String> reasons = new ArrayList<>();
        int score = 0;

        score += CATEGORY_MAX_SCORE;
        reasons.add("Exact category match: " + donation.getCategory()
                + " (+" + CATEGORY_MAX_SCORE + ")");

        boolean sameCity = donation.getCity() != null && request.getCity() != null
                && donation.getCity().trim().equalsIgnoreCase(request.getCity().trim());

        if (sameCity) {
            score += LOCATION_MAX_SCORE;
            reasons.add("Same city match: " + request.getCity().trim()
                    + " (+" + LOCATION_MAX_SCORE + ")");
        } else {
            reasons.add("Different cities (donation in " + donation.getCity()
                    + ", request in " + request.getCity() + ") (+0)");
        }

        int donationQty = donation.getQuantity();
        int requestedQty = request.getQuantity();
        int fulfillableQty = Math.min(donationQty, requestedQty);

        if (donationQty >= requestedQty) {
            score += QUANTITY_MAX_SCORE;
            reasons.add("Sufficient quantity: " + donationQty + " available covers "
                    + requestedQty + " requested (+" + QUANTITY_MAX_SCORE + ")");
        } else {
            int partialScore = Math.min(QUANTITY_MAX_SCORE - 1,
                    Math.max(1, (int) Math.round(
                            (double) QUANTITY_MAX_SCORE * donationQty / requestedQty
                    )));
            score += partialScore;
            reasons.add("Partial quantity match: can fulfill " + fulfillableQty
                    + " of " + requestedQty + " requested (+" + partialScore + ")");
        }

        int urgencyScore = scoreUrgency(request.getUrgency());
        score += urgencyScore;
        reasons.add("NGO request urgency is " + request.getUrgency()
                + " (+" + urgencyScore + ")");

        long daysWaiting = request.getCreatedAt() != null
                ? Math.max(0, ChronoUnit.DAYS.between(
                        request.getCreatedAt(), referenceNow
                ))
                : 0;

        int waitingScore = scoreWaitingTime(daysWaiting);
        score += waitingScore;
        reasons.add("Request open for " + daysWaiting + " day(s) (+"
                + waitingScore + ")");

        return Optional.of(new MatchRecommendation(
                donation.getId(),
                donation.getTitle(),
                request.getId(),
                request.getTitle(),
                donationQty,
                requestedQty,
                fulfillableQty,
                score,
                List.copyOf(reasons),
                donation.getCity(),
                request.getCity(),
                request.getUrgency()
        ));
    }

    private List<MatchRecommendation> matchForDonor(Long donorId, LocalDateTime now) {
        List<Donation> donations =
                donationRepository.findByDonorIdAndStatusOrderByCreatedAtDesc(
                        donorId, DonationStatus.AVAILABLE
                );

        if (donations.isEmpty()) {
            return List.of();
        }

        Set<DonationCategory> categories = donations.stream()
                .map(Donation::getCategory)
                .collect(Collectors.toSet());

        Map<DonationCategory, List<ResourceRequest>> requestsByCategory =
                resourceRequestRepository
                        .findByStatusInAndCategoryInOrderByCreatedAtAsc(
                                MATCHABLE_REQUEST_STATUSES, categories
                        )
                        .stream()
                        .collect(Collectors.groupingBy(ResourceRequest::getCategory));

        return scoreGroupedPairs(donations, requestsByCategory, now);
    }

    private List<MatchRecommendation> matchForNgo(Long ngoId, LocalDateTime now) {
        List<ResourceRequest> requests =
                resourceRequestRepository.findByNgoIdAndStatusInOrderByCreatedAtAsc(
                        ngoId, MATCHABLE_REQUEST_STATUSES
                );

        if (requests.isEmpty()) {
            return List.of();
        }

        Set<DonationCategory> categories = requests.stream()
                .map(ResourceRequest::getCategory)
                .collect(Collectors.toSet());

        List<Donation> donations =
                donationRepository.findByStatusAndCategoryInOrderByCreatedAtDesc(
                        DonationStatus.AVAILABLE, categories
                );

        Map<DonationCategory, List<ResourceRequest>> requestsByCategory =
                requests.stream()
                        .collect(Collectors.groupingBy(ResourceRequest::getCategory));

        return scoreGroupedPairs(donations, requestsByCategory, now);
    }

    private List<MatchRecommendation> matchAll(LocalDateTime now) {
        List<Donation> donations =
                donationRepository.findByStatusOrderByCreatedAtDesc(
                        DonationStatus.AVAILABLE
                );

        if (donations.isEmpty()) {
            return List.of();
        }

        List<ResourceRequest> requests =
                resourceRequestRepository.findByStatusInOrderByCreatedAtDesc(
                        MATCHABLE_REQUEST_STATUSES
                );

        Map<DonationCategory, List<ResourceRequest>> requestsByCategory =
                requests.stream()
                        .collect(Collectors.groupingBy(ResourceRequest::getCategory));

        return scoreGroupedPairs(donations, requestsByCategory, now);
    }

    private List<MatchRecommendation> scoreGroupedPairs(
            List<Donation> donations,
            Map<DonationCategory, List<ResourceRequest>> requestsByCategory,
            LocalDateTime now
    ) {
        List<MatchRecommendation> recommendations = new ArrayList<>();

        for (Donation donation : donations) {
            List<ResourceRequest> requests = requestsByCategory.getOrDefault(
                    donation.getCategory(), List.of()
            );

            for (ResourceRequest request : requests) {
                evaluateMatch(donation, request, now)
                        .ifPresent(recommendations::add);
            }
        }

        recommendations.sort(recommendationComparator());
        return recommendations;
    }

    private boolean isMatchableRequest(ResourceRequest request) {
        return request != null
                && request.getStatus() != null
                && MATCHABLE_REQUEST_STATUSES.contains(request.getStatus());
    }

    private int scoreUrgency(RequestUrgency urgency) {
        return switch (urgency) {
            case CRITICAL -> URGENCY_MAX_SCORE;
            case HIGH -> 12;
            case MEDIUM -> 8;
            case LOW -> 4;
        };
    }

    private boolean unitsMatch(String donationUnit, String requestUnit) {
        if (donationUnit == null || requestUnit == null) {
            return false;
        }

        String normalizedDonation = normalizeUnit(donationUnit);
        String normalizedRequest = normalizeUnit(requestUnit);

        return !normalizedDonation.isEmpty()
                && normalizedDonation.equals(normalizedRequest);
    }

    private String normalizeUnit(String unit) {
        String normalized = unit.trim().toLowerCase(Locale.ROOT);

        if (normalized.equals("peices") || normalized.equals("piece")) {
            normalized = "pieces";
        }

        return normalized;
    }

    private int scoreWaitingTime(long daysWaiting) {
        if (daysWaiting >= 14) return WAITING_TIME_MAX_SCORE;
        if (daysWaiting >= 7) return 8;
        if (daysWaiting >= 3) return 6;
        if (daysWaiting >= 1) return 4;
        return 2;
    }

    private Comparator<MatchRecommendation> recommendationComparator() {
        return Comparator.comparingInt(MatchRecommendation::matchScore).reversed()
                .thenComparingInt(rec -> -urgencyRank(rec.urgency()))
                .thenComparing(
                        MatchRecommendation::donationId,
                        Comparator.nullsLast(Comparator.naturalOrder())
                )
                .thenComparing(
                        MatchRecommendation::requestId,
                        Comparator.nullsLast(Comparator.naturalOrder())
                );
    }

    private int urgencyRank(RequestUrgency urgency) {
        return switch (urgency) {
            case CRITICAL -> 4;
            case HIGH -> 3;
            case MEDIUM -> 2;
            case LOW -> 1;
        };
    }

    private User loadUserByEmail(String email) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);

        return userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new UsernameNotFoundException(
                        "User not found with email: " + normalizedEmail
                ));
    }
}
