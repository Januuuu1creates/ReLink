package com.relink.service;

import com.relink.dto.CreateDonationRequest;
import com.relink.dto.DonationResponse;
import com.relink.dto.UpdateDonationStatusRequest;
import com.relink.exception.DonationNotFoundException;
import com.relink.exception.UnauthorizedDonationActionException;
import com.relink.model.Donation;
import com.relink.model.DonationCategory;
import com.relink.model.DonationCondition;
import com.relink.model.DonationStatus;
import com.relink.model.User;
import com.relink.model.UserRole;
import com.relink.repository.DonationRepository;
import com.relink.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DonationServiceTest {

    @Mock
    private DonationRepository donationRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private DonationService donationService;

    @Test
    void createDonationSetsAvailableStatusAndLinksAuthenticatedDonor() {
        User donor = new User("Asha Verma", "asha@donor.org", "hashed", "9876543210", UserRole.DONOR);
        ReflectionTestUtils.setField(donor, "id", 10L);

        CreateDonationRequest request = new CreateDonationRequest(
                "Warm Wool Blankets",
                "10 clean winter blankets",
                DonationCategory.BLANKETS,
                10,
                "pieces",
                DonationCondition.GOOD,
                "12 MG Road",
                "Bengaluru",
                "560001"
        );

        when(userRepository.findByEmail("asha@donor.org")).thenReturn(Optional.of(donor));
        when(donationRepository.save(any(Donation.class))).thenAnswer(inv -> {
            Donation d = inv.getArgument(0);
            ReflectionTestUtils.setField(d, "id", 100L);
            return d;
        });

        DonationResponse response = donationService.createDonation(request, "asha@donor.org");

        assertThat(response.id()).isEqualTo(100L);
        assertThat(response.status()).isEqualTo(DonationStatus.AVAILABLE);
        assertThat(response.donorId()).isEqualTo(10L);
        assertThat(response.donorName()).isEqualTo("Asha Verma");
        assertThat(response.category()).isEqualTo(DonationCategory.BLANKETS);
    }

    @Test
    void createDonationRejectsNonDonorRole() {
        User ngoUser = new User("Care NGO", "care@ngo.org", "hashed", "9876543210", UserRole.NGO);
        CreateDonationRequest request = new CreateDonationRequest(
                "Blankets", "desc", DonationCategory.BLANKETS, 5, "pieces",
                DonationCondition.NEW, "Addr", "Delhi", "110001"
        );

        when(userRepository.findByEmail("care@ngo.org")).thenReturn(Optional.of(ngoUser));

        assertThatThrownBy(() -> donationService.createDonation(request, "care@ngo.org"))
                .isInstanceOf(UnauthorizedDonationActionException.class);
        verify(donationRepository, never()).save(any());
    }

    @Test
    void getDonationByIdThrowsWhenMissing() {
        when(donationRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> donationService.getDonationById(999L))
                .isInstanceOf(DonationNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void updateDonationStatusAllowsOwnerAndAdminButRejectsOtherDonors() {
        User owner = new User("Owner", "owner@donor.org", "hashed", null, UserRole.DONOR);
        ReflectionTestUtils.setField(owner, "id", 1L);

        User otherDonor = new User("Other", "other@donor.org", "hashed", null, UserRole.DONOR);
        ReflectionTestUtils.setField(otherDonor, "id", 2L);

        User admin = new User("Admin", "admin@relink.org", "hashed", null, UserRole.ADMIN);
        ReflectionTestUtils.setField(admin, "id", 3L);

        Donation donation = new Donation(
                "Winter Jackets", "5 warm jackets", DonationCategory.JACKETS,
                5, "pieces", DonationCondition.GOOD, "1 Park St", "Kolkata", "700016", owner
        );
        ReflectionTestUtils.setField(donation, "id", 50L);

        when(donationRepository.findById(50L)).thenReturn(Optional.of(donation));
        when(userRepository.findByEmail("other@donor.org")).thenReturn(Optional.of(otherDonor));
        when(userRepository.findByEmail("owner@donor.org")).thenReturn(Optional.of(owner));
        when(userRepository.findByEmail("admin@relink.org")).thenReturn(Optional.of(admin));
        when(donationRepository.save(any(Donation.class))).thenAnswer(inv -> inv.getArgument(0));

        // Non-owner donor is rejected
        assertThatThrownBy(() -> donationService.updateDonationStatus(
                50L, new UpdateDonationStatusRequest(DonationStatus.CANCELLED), "other@donor.org"))
                .isInstanceOf(UnauthorizedDonationActionException.class);

        // Owner succeeds
        DonationResponse ownerUpdated = donationService.updateDonationStatus(
                50L, new UpdateDonationStatusRequest(DonationStatus.RESERVED), "owner@donor.org");
        assertThat(ownerUpdated.status()).isEqualTo(DonationStatus.RESERVED);

        // Admin succeeds
        DonationResponse adminUpdated = donationService.updateDonationStatus(
                50L, new UpdateDonationStatusRequest(DonationStatus.DONATED), "admin@relink.org");
        assertThat(adminUpdated.status()).isEqualTo(DonationStatus.DONATED);
    }

    @Test
    void getAvailableDonationsFiltersByCategoryAndCity() {
        User donor = new User("Donor", "d@donor.org", "hashed", null, UserRole.DONOR);
        ReflectionTestUtils.setField(donor, "id", 1L);
        Donation d = new Donation(
                "Blankets", "desc", DonationCategory.BLANKETS,
                4, "pieces", DonationCondition.NEW, "Addr", "Delhi", "110001", donor
        );
        when(donationRepository.findByStatusAndCategoryAndCityIgnoreCaseOrderByCreatedAtDesc(
                DonationStatus.AVAILABLE, DonationCategory.BLANKETS, "Delhi"))
                .thenReturn(List.of(d));

        List<DonationResponse> result = donationService.getAvailableDonations(DonationCategory.BLANKETS, "Delhi");
        assertThat(result).hasSize(1);
        assertThat(result.get(0).city()).isEqualTo("Delhi");
    }
}
