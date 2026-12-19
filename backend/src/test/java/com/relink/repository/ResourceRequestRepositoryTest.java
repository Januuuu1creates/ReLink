package com.relink.repository;

import com.relink.model.DonationCategory;
import com.relink.model.RequestStatus;
import com.relink.model.RequestUrgency;
import com.relink.model.ResourceRequest;
import com.relink.model.User;
import com.relink.model.UserRole;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class ResourceRequestRepositoryTest {

    @Autowired
    private ResourceRequestRepository resourceRequestRepository;

    @Autowired
    private UserRepository userRepository;

    @Test
    void queriesOpenRequestsByCategoryCityUrgencyAndNgo() {
        User ngo = userRepository.saveAndFlush(
                new User("Hope Foundation", "hope@ngo.org", "$2a$10$hashvalueplaceholder", "9876543210", UserRole.NGO)
        );

        ResourceRequest openBlankets = new ResourceRequest(
                "Urgent Blankets",
                "For winter shelter",
                DonationCategory.BLANKETS,
                30,
                "pieces",
                RequestUrgency.CRITICAL,
                LocalDate.now().plusDays(5),
                "10 Relief Lane",
                "Shimla",
                "171001",
                ngo
        );

        ResourceRequest cancelledFood = new ResourceRequest(
                "Dry Rations",
                "Food packets",
                DonationCategory.FOOD,
                100,
                "packets",
                RequestUrgency.MEDIUM,
                null,
                "10 Relief Lane",
                "Shimla",
                "171001",
                ngo
        );
        cancelledFood.setStatus(RequestStatus.CANCELLED);

        ResourceRequest savedOpen = resourceRequestRepository.saveAndFlush(openBlankets);
        resourceRequestRepository.saveAndFlush(cancelledFood);

        assertThat(savedOpen.getId()).isNotNull();
        assertThat(savedOpen.getCreatedAt()).isNotNull();
        assertThat(savedOpen.getStatus()).isEqualTo(RequestStatus.OPEN);

        List<ResourceRequest> openList = resourceRequestRepository.findByStatusOrderByCreatedAtDesc(RequestStatus.OPEN);
        assertThat(openList).hasSize(1);

        List<ResourceRequest> filtered = resourceRequestRepository.findFilteredRequests(
                RequestStatus.OPEN, DonationCategory.BLANKETS, "shimla", RequestUrgency.CRITICAL
        );
        assertThat(filtered).hasSize(1);

        List<ResourceRequest> byNgo = resourceRequestRepository.findByNgoIdOrderByCreatedAtDesc(ngo.getId());
        assertThat(byNgo).hasSize(2);
    }
}
