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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ResourceRequestServiceTest {

    @Mock
    private ResourceRequestRepository resourceRequestRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private ResourceRequestService resourceRequestService;

    @Test
    void createRequestSetsOpenStatusAndLinksNgo() {
        User ngo = new User("Winter Aid NGO", "aid@ngo.org", "hashed", "9876543210", UserRole.NGO);
        ReflectionTestUtils.setField(ngo, "id", 5L);

        CreateResourceRequest payload = new CreateResourceRequest(
                "Emergency Blankets Needed",
                "Need 50 warm blankets for night shelter",
                DonationCategory.BLANKETS,
                50,
                "pieces",
                RequestUrgency.CRITICAL,
                LocalDate.now().plusDays(7),
                "14 Shelter Road",
                "Delhi",
                "110002"
        );

        when(userRepository.findByEmail("aid@ngo.org")).thenReturn(Optional.of(ngo));
        when(resourceRequestRepository.save(any(ResourceRequest.class))).thenAnswer(inv -> {
            ResourceRequest r = inv.getArgument(0);
            ReflectionTestUtils.setField(r, "id", 200L);
            return r;
        });

        ResourceRequestResponse response = resourceRequestService.createRequest(payload, "aid@ngo.org");

        assertThat(response.id()).isEqualTo(200L);
        assertThat(response.status()).isEqualTo(RequestStatus.OPEN);
        assertThat(response.urgency()).isEqualTo(RequestUrgency.CRITICAL);
        assertThat(response.ngoId()).isEqualTo(5L);
        assertThat(response.ngoName()).isEqualTo("Winter Aid NGO");
    }

    @Test
    void createRequestRejectsDonorRole() {
        User donor = new User("Donor", "donor@relink.org", "hashed", null, UserRole.DONOR);
        CreateResourceRequest payload = new CreateResourceRequest(
                "Title", "Desc", DonationCategory.BLANKETS, 10, "pieces",
                RequestUrgency.HIGH, null, "Addr", "Delhi", "110001"
        );

        when(userRepository.findByEmail("donor@relink.org")).thenReturn(Optional.of(donor));

        assertThatThrownBy(() -> resourceRequestService.createRequest(payload, "donor@relink.org"))
                .isInstanceOf(UnauthorizedRequestActionException.class);
        verify(resourceRequestRepository, never()).save(any());
    }

    @Test
    void cancelRequestValidatesOwnershipAndOpenStatus() {
        User ownerNgo = new User("Owner NGO", "owner@ngo.org", "hashed", null, UserRole.NGO);
        ReflectionTestUtils.setField(ownerNgo, "id", 1L);
        User otherNgo = new User("Other NGO", "other@ngo.org", "hashed", null, UserRole.NGO);
        ReflectionTestUtils.setField(otherNgo, "id", 2L);

        ResourceRequest req = new ResourceRequest(
                "Warm Coats", "Need 20 coats", DonationCategory.JACKETS,
                20, "pieces", RequestUrgency.HIGH, null, "10 Main St", "Jaipur", "302001", ownerNgo
        );
        ReflectionTestUtils.setField(req, "id", 77L);

        when(resourceRequestRepository.findById(77L)).thenReturn(Optional.of(req));
        when(userRepository.findByEmail("other@ngo.org")).thenReturn(Optional.of(otherNgo));
        when(userRepository.findByEmail("owner@ngo.org")).thenReturn(Optional.of(ownerNgo));
        when(resourceRequestRepository.save(any(ResourceRequest.class))).thenAnswer(inv -> inv.getArgument(0));

        // Other NGO rejected
        assertThatThrownBy(() -> resourceRequestService.cancelRequest(77L, "other@ngo.org"))
                .isInstanceOf(UnauthorizedRequestActionException.class);

        // Owner cancels OPEN request
        ResourceRequestResponse cancelled = resourceRequestService.cancelRequest(77L, "owner@ngo.org");
        assertThat(cancelled.status()).isEqualTo(RequestStatus.CANCELLED);

        // Cancelling already-cancelled request fails
        assertThatThrownBy(() -> resourceRequestService.cancelRequest(77L, "owner@ngo.org"))
                .isInstanceOf(InvalidRequestStateException.class);
    }

    @Test
    void getRequestByIdThrowsWhenNotFound() {
        when(resourceRequestRepository.findById(404L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> resourceRequestService.getRequestById(404L))
                .isInstanceOf(ResourceRequestNotFoundException.class);
    }
}
