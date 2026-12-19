package com.relink.service;

import com.relink.dto.MatchRecommendation;
import com.relink.model.Donation;
import com.relink.model.DonationCategory;
import com.relink.model.DonationCondition;
import com.relink.model.DonationStatus;
import com.relink.model.RequestStatus;
import com.relink.model.RequestUrgency;
import com.relink.model.ResourceRequest;
import com.relink.model.User;
import com.relink.model.UserRole;
import com.relink.repository.DonationRepository;
import com.relink.repository.ResourceRequestRepository;
import com.relink.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
class MatchingServiceTest {

    @Mock
    private DonationRepository donationRepository;

    @Mock
    private ResourceRequestRepository resourceRequestRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private MatchingService matchingService;

    @Test
    void evaluateMatchScores100ForIdealMatch() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 20, 12, 0);
        Donation donation = buildDonation(1L, DonationCategory.BLANKETS, 50, "Delhi", DonationStatus.AVAILABLE);
        ResourceRequest request = buildRequest(10L, DonationCategory.BLANKETS, 40, "delhi",
                RequestUrgency.CRITICAL, RequestStatus.OPEN, now.minusDays(15));

        Optional<MatchRecommendation> result = matchingService.evaluateMatch(donation, request, now);

        assertThat(result).isPresent();
        MatchRecommendation rec = result.get();
        assertThat(rec.matchScore()).isEqualTo(100);
        assertThat(rec.suggestedFulfillableQuantity()).isEqualTo(40);
        assertThat(rec.matchingReasons()).anyMatch(r -> r.contains("Exact category match"));
        assertThat(rec.matchingReasons()).anyMatch(r -> r.contains("Same city match"));
    }

    @Test
    void evaluateMatchRejectsDifferentCategories() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 20, 12, 0);
        Donation donation = buildDonation(1L, DonationCategory.BOOKS, 20, "Delhi", DonationStatus.AVAILABLE);
        ResourceRequest request = buildRequest(10L, DonationCategory.BLANKETS, 20, "Delhi",
                RequestUrgency.CRITICAL, RequestStatus.OPEN, now.minusDays(10));

        assertThat(matchingService.evaluateMatch(donation, request, now)).isEmpty();
    }

    @Test
    void evaluateMatchHandlesPartialQuantityWithoutOverAllocating() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 20, 12, 0);
        Donation partialDonation = buildDonation(1L, DonationCategory.WINTER_CLOTHES, 10, "Delhi", DonationStatus.AVAILABLE);
        Donation fullDonation = buildDonation(2L, DonationCategory.WINTER_CLOTHES, 40, "Delhi", DonationStatus.AVAILABLE);
        ResourceRequest request = buildRequest(10L, DonationCategory.WINTER_CLOTHES, 40, "Delhi",
                RequestUrgency.HIGH, RequestStatus.OPEN, now.minusDays(5));

        MatchRecommendation partial = matchingService.evaluateMatch(partialDonation, request, now).orElseThrow();
        MatchRecommendation full = matchingService.evaluateMatch(fullDonation, request, now).orElseThrow();

        assertThat(partial.suggestedFulfillableQuantity()).isEqualTo(10);
        assertThat(full.suggestedFulfillableQuantity()).isEqualTo(40);
        assertThat(full.matchScore()).isGreaterThan(partial.matchScore());
    }

    @Test
    void evaluateMatchPrioritizesHigherUrgencyAndLongerWaitingTime() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 20, 12, 0);
        Donation donation = buildDonation(1L, DonationCategory.JACKETS, 20, "Shimla", DonationStatus.AVAILABLE);

        ResourceRequest criticalOld = buildRequest(10L, DonationCategory.JACKETS, 20, "Shimla",
                RequestUrgency.CRITICAL, RequestStatus.OPEN, now.minusDays(14));
        ResourceRequest lowNew = buildRequest(11L, DonationCategory.JACKETS, 20, "Shimla",
                RequestUrgency.LOW, RequestStatus.OPEN, now.minusHours(2));
        ResourceRequest lowOld = buildRequest(12L, DonationCategory.JACKETS, 20, "Shimla",
                RequestUrgency.LOW, RequestStatus.OPEN, now.minusDays(14));

        int scoreCriticalOld = matchingService.evaluateMatch(donation, criticalOld, now).orElseThrow().matchScore();
        int scoreLowOld = matchingService.evaluateMatch(donation, lowOld, now).orElseThrow().matchScore();
        int scoreLowNew = matchingService.evaluateMatch(donation, lowNew, now).orElseThrow().matchScore();

        assertThat(scoreCriticalOld).isGreaterThan(scoreLowOld);
        assertThat(scoreLowOld).isGreaterThan(scoreLowNew);
    }

    @Test
    void evaluateMatchExcludesNonAvailableDonationsAndNonOpenRequests() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 20, 12, 0);
        Donation reservedDonation = buildDonation(1L, DonationCategory.BLANKETS, 10, "Delhi", DonationStatus.RESERVED);
        ResourceRequest openRequest = buildRequest(10L, DonationCategory.BLANKETS, 10, "Delhi",
                RequestUrgency.HIGH, RequestStatus.OPEN, now.minusDays(2));

        Donation availableDonation = buildDonation(2L, DonationCategory.BLANKETS, 10, "Delhi", DonationStatus.AVAILABLE);
        ResourceRequest cancelledRequest = buildRequest(11L, DonationCategory.BLANKETS, 10, "Delhi",
                RequestUrgency.HIGH, RequestStatus.CANCELLED, now.minusDays(2));

        assertThat(matchingService.evaluateMatch(reservedDonation, openRequest, now)).isEmpty();
        assertThat(matchingService.evaluateMatch(availableDonation, cancelledRequest, now)).isEmpty();
    }

    @Test
    void evaluateMatchRejectsIncompatibleUnitsWithoutScoringQuantity() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 20, 12, 0);
        Donation donation = buildDonation(1L, DonationCategory.FOOD, 20, "Delhi", DonationStatus.AVAILABLE);
        ReflectionTestUtils.setField(donation, "unit", "pieces");

        ResourceRequest request = buildRequest(10L, DonationCategory.FOOD, 20, "Delhi",
                RequestUrgency.HIGH, RequestStatus.OPEN, now.minusDays(7));
        ReflectionTestUtils.setField(request, "unit", "kg");

        assertThat(matchingService.evaluateMatch(donation, request, now)).isEmpty();
    }

    @Test
    void evaluateMatchAcceptsUnitsThatDifferOnlyByWhitespaceOrCase() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 20, 12, 0);
        Donation donation = buildDonation(1L, DonationCategory.FOOD, 20, "Delhi", DonationStatus.AVAILABLE);
        ReflectionTestUtils.setField(donation, "unit", " KG ");

        ResourceRequest request = buildRequest(10L, DonationCategory.FOOD, 20, "Delhi",
                RequestUrgency.HIGH, RequestStatus.OPEN, now.minusDays(7));
        ReflectionTestUtils.setField(request, "unit", "kg");

        assertThat(matchingService.evaluateMatch(donation, request, now)).isPresent();
    }

    @Test
    void waitingTimeScoringUsesBoundaryAndAdjacentValues() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 20, 12, 0);
        Donation donation = buildDonation(1L, DonationCategory.BLANKETS, 20, "Delhi", DonationStatus.AVAILABLE);

        assertWaitingTimeScore(donation, now, 0, 2);
        assertWaitingTimeScore(donation, now, 1, 4);
        assertWaitingTimeScore(donation, now, 2, 4);
        assertWaitingTimeScore(donation, now, 3, 6);
        assertWaitingTimeScore(donation, now, 4, 6);
        assertWaitingTimeScore(donation, now, 7, 8);
        assertWaitingTimeScore(donation, now, 6, 6);
        assertWaitingTimeScore(donation, now, 8, 8);
        assertWaitingTimeScore(donation, now, 13, 8);
        assertWaitingTimeScore(donation, now, 14, 10);
        assertWaitingTimeScore(donation, now, 15, 10);
    }

    @Test
    void equalScoreRecommendationsSortDeterministicallyByUrgencyThenIds() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 20, 12, 0);
        Donation donation = buildDonation(1L, DonationCategory.BLANKETS, 20, "Delhi", DonationStatus.AVAILABLE);

        ResourceRequest criticalRequest = buildRequest(30L, DonationCategory.BLANKETS, 20, "Delhi",
                RequestUrgency.CRITICAL, RequestStatus.OPEN, now.minusDays(14));
        ResourceRequest highRequest = buildRequest(20L, DonationCategory.BLANKETS, 20, "Delhi",
                RequestUrgency.HIGH, RequestStatus.OPEN, now.minusDays(14));
        ResourceRequest criticalLowerIdRequest = buildRequest(10L, DonationCategory.BLANKETS, 20, "Delhi",
                RequestUrgency.CRITICAL, RequestStatus.OPEN, now.minusDays(14));

        MatchRecommendation critical = matchingService.evaluateMatch(donation, criticalRequest, now).orElseThrow();
        MatchRecommendation high = matchingService.evaluateMatch(donation, highRequest, now).orElseThrow();
        MatchRecommendation criticalLowerId = matchingService.evaluateMatch(
                donation, criticalLowerIdRequest, now
        ).orElseThrow();

        assertThat(critical.matchScore()).isEqualTo(criticalLowerId.matchScore()).isEqualTo(100);
        assertThat(high.matchScore()).isLessThan(100);

        List<MatchRecommendation> recommendations = new ArrayList<>(List.of(high, critical, criticalLowerId));
        Comparator<MatchRecommendation> comparator = ReflectionTestUtils.invokeMethod(
                matchingService, "recommendationComparator"
        );
        recommendations.sort(comparator);

        assertThat(recommendations)
                .extracting(MatchRecommendation::requestId)
                .containsExactly(10L, 30L, 20L);
    }

    private void assertWaitingTimeScore(
            Donation donation,
            LocalDateTime now,
            int daysWaiting,
            int expectedWaitingPoints
    ) {
        ResourceRequest request = buildRequest(
                10L + daysWaiting,
                DonationCategory.BLANKETS,
                20,
                "Delhi",
                RequestUrgency.LOW,
                RequestStatus.OPEN,
                now.minusDays(daysWaiting)
        );

        MatchRecommendation recommendation = matchingService
                .evaluateMatch(donation, request, now)
                .orElseThrow();

        assertThat(recommendation.matchScore())
                .isEqualTo(MatchingService.CATEGORY_MAX_SCORE + MatchingService.LOCATION_MAX_SCORE
                        + MatchingService.QUANTITY_MAX_SCORE
                        + 4 + expectedWaitingPoints);
        assertThat(recommendation.matchingReasons())
                .anyMatch(reason -> reason.contains("Request open for " + daysWaiting + " day(s)")
                        && reason.contains("(+" + expectedWaitingPoints + ")"));
    }

    private Donation buildDonation(
            Long id, DonationCategory category, int qty, String city, DonationStatus status
    ) {
        User donor = new User("Donor", "d@relink.org", "hash", null, UserRole.DONOR);
        ReflectionTestUtils.setField(donor, "id", 100L);
        Donation donation = new Donation(
                "Donation " + id, "Desc", category, qty, "pieces",
                DonationCondition.GOOD, "Addr", city, "110001", donor
        );
        donation.setStatus(status);
        ReflectionTestUtils.setField(donation, "id", id);
        return donation;
    }

    private ResourceRequest buildRequest(
            Long id, DonationCategory category, int qty, String city,
            RequestUrgency urgency, RequestStatus status, LocalDateTime createdAt
    ) {
        User ngo = new User("NGO", "n@relink.org", "hash", null, UserRole.NGO);
        ReflectionTestUtils.setField(ngo, "id", 200L);
        ResourceRequest req = new ResourceRequest(
                "Request " + id, "Desc", category, qty, "pieces",
                urgency, null, "Addr", city, "110001", ngo
        );
        req.setStatus(status);
        ReflectionTestUtils.setField(req, "id", id);
        ReflectionTestUtils.setField(req, "createdAt", createdAt);
        return req;
    }
}
