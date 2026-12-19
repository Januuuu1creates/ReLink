package com.relink.repository;

import com.relink.model.AllocationStatus;
import com.relink.model.Donation;
import com.relink.model.DonationAllocation;
import com.relink.model.DonationCategory;
import com.relink.model.DonationCondition;
import com.relink.model.RequestUrgency;
import com.relink.model.ResourceRequest;
import com.relink.model.User;
import com.relink.model.UserRole;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class DonationAllocationRepositoryTest {

    @Autowired
    private DonationAllocationRepository allocationRepository;

    @Autowired
    private DonationRepository donationRepository;

    @Autowired
    private ResourceRequestRepository resourceRequestRepository;

    @Autowired
    private UserRepository userRepository;

    @Test
    void persistsAllocationAndChecksActiveDuplicates() {
        User donor = userRepository.saveAndFlush(
                new User("Donor", "donor@repo.org", "$2a$10$hashplaceholder", null, UserRole.DONOR)
        );
        User ngo = userRepository.saveAndFlush(
                new User("NGO", "ngo@repo.org", "$2a$10$hashplaceholder", null, UserRole.NGO)
        );

        Donation donation = donationRepository.saveAndFlush(new Donation(
                "Blankets", "Warm", DonationCategory.BLANKETS, 20, "pieces",
                DonationCondition.NEW, "Addr", "Delhi", "110001", donor
        ));
        ResourceRequest request = resourceRequestRepository.saveAndFlush(new ResourceRequest(
                "Need Blankets", "Urgent", DonationCategory.BLANKETS, 15, "pieces",
                RequestUrgency.HIGH, null, "Addr2", "Delhi", "110002", ngo
        ));

        DonationAllocation saved = allocationRepository.saveAndFlush(
                new DonationAllocation(donation, request, donor, ngo, 10)
        );

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getStatus()).isEqualTo(AllocationStatus.PENDING);
        assertThat(saved.getCreatedAt()).isNotNull();

        boolean exists = allocationRepository.existsByDonationIdAndResourceRequestIdAndStatusIn(
                donation.getId(), request.getId(), List.of(AllocationStatus.PENDING, AllocationStatus.ACCEPTED)
        );
        assertThat(exists).isTrue();
        assertThat(allocationRepository.findByDonorIdOrderByCreatedAtDesc(donor.getId())).hasSize(1);
        assertThat(allocationRepository.findByNgoIdOrderByCreatedAtDesc(ngo.getId())).hasSize(1);
    }
}
