
package com.relink.service;

import com.relink.dto.AllocationResponse;
import com.relink.dto.CreateAllocationRequest;
import com.relink.dto.UpdateAllocationStatusRequest;
import com.relink.exception.DuplicateAllocationException;
import com.relink.exception.InvalidAllocationStateException;
import com.relink.exception.UnauthorizedAllocationActionException;
import com.relink.model.AllocationStatus;
import com.relink.model.Donation;
import com.relink.model.DonationAllocation;
import com.relink.model.DonationCategory;
import com.relink.model.DonationCondition;
import com.relink.model.DonationStatus;
import com.relink.model.RequestStatus;
import com.relink.model.RequestUrgency;
import com.relink.model.ResourceRequest;
import com.relink.model.User;
import com.relink.model.UserRole;
import com.relink.repository.DonationAllocationRepository;
import com.relink.repository.DonationRepository;
import com.relink.repository.ResourceRequestRepository;
import com.relink.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AllocationServiceTest {

    @Mock
    private DonationAllocationRepository allocationRepository;

    @Mock
    private DonationRepository donationRepository;

    @Mock
    private ResourceRequestRepository resourceRequestRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private AllocationService allocationService;

    @Test
    void createAllocationRejectsCategoryAndUnitMismatch() {
        User donor = buildUser(1L, "donor@relink.org", UserRole.DONOR);
        User ngo = buildUser(2L, "ngo@relink.org", UserRole.NGO);
        Donation donation = buildDonation(10L, donor, DonationCategory.BLANKETS, 20, "pieces");
        ResourceRequest wrongCatReq = buildRequest(20L, ngo, DonationCategory.BOOKS, 10, "pieces");
        ResourceRequest wrongUnitReq = buildRequest(21L, ngo, DonationCategory.BLANKETS, 10, "kg");

        when(userRepository.findByEmail("ngo@relink.org")).thenReturn(Optional.of(ngo));
        when(donationRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(donation));
        when(resourceRequestRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(wrongCatReq));
        when(resourceRequestRepository.findByIdForUpdate(21L)).thenReturn(Optional.of(wrongUnitReq));

        assertThatThrownBy(() -> allocationService.createAllocation(
                new CreateAllocationRequest(10L, 20L, 5), "ngo@relink.org"))
                .isInstanceOf(InvalidAllocationStateException.class)
                .hasMessageContaining("category");

        assertThatThrownBy(() -> allocationService.createAllocation(
                new CreateAllocationRequest(10L, 21L, 5), "ngo@relink.org"))
                .isInstanceOf(InvalidAllocationStateException.class)
                .hasMessageContaining("unit");
    }

    @Test
    void createAllocationRejectsDuplicateActiveAllocation() {
        User donor = buildUser(1L, "donor@relink.org", UserRole.DONOR);
        User ngo = buildUser(2L, "ngo@relink.org", UserRole.NGO);
        Donation donation = buildDonation(10L, donor, DonationCategory.BLANKETS, 20, "pieces");
        ResourceRequest request = buildRequest(20L, ngo, DonationCategory.BLANKETS, 10, "pieces");

        when(userRepository.findByEmail("ngo@relink.org")).thenReturn(Optional.of(ngo));
        when(donationRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(donation));
        when(resourceRequestRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(request));
        when(allocationRepository.existsByDonationIdAndResourceRequestIdAndStatusIn(any(), any(), any()))
                .thenReturn(true);

        assertThatThrownBy(() -> allocationService.createAllocation(
                new CreateAllocationRequest(10L, 20L, 5), "ngo@relink.org"))
                .isInstanceOf(DuplicateAllocationException.class);
    }

    @Test
    void acceptAllocationUpdatesQuantitiesAndStatuses() {
        User donor = buildUser(1L, "donor@relink.org", UserRole.DONOR);
        User ngo = buildUser(2L, "ngo@relink.org", UserRole.NGO);
        Donation donation = buildDonation(10L, donor, DonationCategory.BLANKETS, 10, "pieces");
        ResourceRequest request = buildRequest(20L, ngo, DonationCategory.BLANKETS, 15, "pieces");
        DonationAllocation allocation = new DonationAllocation(donation, request, donor, ngo, 10);
        ReflectionTestUtils.setField(allocation, "id", 100L);

        when(allocationRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(allocation));
        when(userRepository.findByEmail("donor@relink.org")).thenReturn(Optional.of(donor));
        when(donationRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(donation));
        when(resourceRequestRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(request));
        when(allocationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        AllocationResponse response = allocationService.acceptAllocation(100L, "donor@relink.org");

        assertThat(response.status()).isEqualTo(AllocationStatus.ACCEPTED);
        assertThat(donation.getQuantity()).isZero();
        assertThat(donation.getStatus()).isEqualTo(DonationStatus.RESERVED);
        assertThat(request.getQuantity()).isEqualTo(5);
        assertThat(request.getStatus()).isEqualTo(RequestStatus.PARTIALLY_FULFILLED);
    }

    @Test
    void updateAllocationStatusBlocksBypassingAcceptanceAndRejectsUnauthorizedUser() {
        User donor = buildUser(1L, "donor@relink.org", UserRole.DONOR);
        User ngo = buildUser(2L, "ngo@relink.org", UserRole.NGO);
        User otherDonor = buildUser(3L, "other@relink.org", UserRole.DONOR);
        Donation donation = buildDonation(10L, donor, DonationCategory.BLANKETS, 10, "pieces");
        ResourceRequest request = buildRequest(20L, ngo, DonationCategory.BLANKETS, 10, "pieces");
        DonationAllocation allocation = new DonationAllocation(donation, request, donor, ngo, 5);
        ReflectionTestUtils.setField(allocation, "id", 100L);

        when(allocationRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(allocation));
        when(userRepository.findByEmail("other@relink.org")).thenReturn(Optional.of(otherDonor));
        when(userRepository.findByEmail("donor@relink.org")).thenReturn(Optional.of(donor));

        assertThatThrownBy(() -> allocationService.updateAllocationStatus(
                100L, new UpdateAllocationStatusRequest(AllocationStatus.PICKUP_SCHEDULED), "other@relink.org"))
                .isInstanceOf(UnauthorizedAllocationActionException.class);

        assertThatThrownBy(() -> allocationService.updateAllocationStatus(
                100L, new UpdateAllocationStatusRequest(AllocationStatus.DELIVERED), "donor@relink.org"))
                .isInstanceOf(InvalidAllocationStateException.class)
                .hasMessageContaining("Invalid allocation status transition");
    }

    @Test
    void cancelAcceptedAllocationRestoresDonationAndRequestQuantities() {
        assertCancellationRestoresQuantities(AllocationStatus.ACCEPTED);
    }

    @Test
    void cancelPickupScheduledAllocationRestoresDonationAndRequestQuantities() {
        assertCancellationRestoresQuantities(AllocationStatus.PICKUP_SCHEDULED);
    }

    @Test
    void cancelledAllocationCannotRestoreQuantitiesTwice() {
        User donor = buildUser(1L, "donor@relink.org", UserRole.DONOR);
        User ngo = buildUser(2L, "ngo@relink.org", UserRole.NGO);

        Donation donation = buildDonation(10L, donor, DonationCategory.BLANKETS, 0, "pieces");
        ResourceRequest request = buildRequest(20L, ngo, DonationCategory.BLANKETS, 0, "pieces");

        ReflectionTestUtils.setField(donation, "status", DonationStatus.AVAILABLE);
        ReflectionTestUtils.setField(request, "status", RequestStatus.PARTIALLY_FULFILLED);

        DonationAllocation allocation = new DonationAllocation(donation, request, donor, ngo, 10);
        ReflectionTestUtils.setField(allocation, "id", 100L);
        ReflectionTestUtils.setField(allocation, "status", AllocationStatus.CANCELLED);

        when(allocationRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(allocation));
        when(userRepository.findByEmail("ngo@relink.org")).thenReturn(Optional.of(ngo));

        assertThatThrownBy(() -> allocationService.updateAllocationStatus(
                100L,
                new UpdateAllocationStatusRequest(AllocationStatus.CANCELLED),
                "ngo@relink.org"))
                .isInstanceOf(InvalidAllocationStateException.class);

        assertThat(donation.getQuantity()).isZero();
        assertThat(request.getQuantity()).isZero();
    }

    private void assertCancellationRestoresQuantities(AllocationStatus startingStatus) {
        User donor = buildUser(1L, "donor@relink.org", UserRole.DONOR);
        User ngo = buildUser(2L, "ngo@relink.org", UserRole.NGO);

        Donation donation = buildDonation(10L, donor, DonationCategory.BLANKETS, 0, "pieces");
        ResourceRequest request = buildRequest(20L, ngo, DonationCategory.BLANKETS, 0, "pieces");

        ReflectionTestUtils.setField(donation, "status", DonationStatus.RESERVED);
        ReflectionTestUtils.setField(request, "status", RequestStatus.FULFILLED);

        DonationAllocation allocation = new DonationAllocation(donation, request, donor, ngo, 10);
        ReflectionTestUtils.setField(allocation, "id", 100L);
        ReflectionTestUtils.setField(allocation, "status", startingStatus);

        when(allocationRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(allocation));
        when(userRepository.findByEmail("ngo@relink.org")).thenReturn(Optional.of(ngo));
        when(donationRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(donation));
        when(resourceRequestRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(request));
        when(allocationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        AllocationResponse response = allocationService.updateAllocationStatus(
                100L,
                new UpdateAllocationStatusRequest(AllocationStatus.CANCELLED),
                "ngo@relink.org");

        assertThat(response.status()).isEqualTo(AllocationStatus.CANCELLED);
        assertThat(donation.getQuantity()).isEqualTo(10);
        assertThat(donation.getStatus()).isEqualTo(DonationStatus.AVAILABLE);
        assertThat(request.getQuantity()).isEqualTo(10);
        assertThat(request.getStatus()).isEqualTo(RequestStatus.PARTIALLY_FULFILLED);
    }

    private User buildUser(Long id, String email, UserRole role) {
        User user = new User("User " + id, email, "hash", null, role);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    private Donation buildDonation(Long id, User donor, DonationCategory cat, int qty, String unit) {
        Donation d = new Donation("Donation", "Desc", cat, qty, unit, DonationCondition.GOOD,
                "Addr", "Delhi", "110001", donor);
        ReflectionTestUtils.setField(d, "id", id);
        return d;
    }

    private ResourceRequest buildRequest(Long id, User ngo, DonationCategory cat, int qty, String unit) {
        ResourceRequest r = new ResourceRequest("Request", "Desc", cat, qty, unit, RequestUrgency.HIGH,
                null, "Addr", "Delhi", "110002", ngo);
        ReflectionTestUtils.setField(r, "id", id);
        return r;
    }
}
