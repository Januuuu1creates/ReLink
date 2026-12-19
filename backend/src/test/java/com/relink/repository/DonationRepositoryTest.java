package com.relink.repository;

import com.relink.model.Donation;
import com.relink.model.DonationCategory;
import com.relink.model.DonationCondition;
import com.relink.model.DonationStatus;
import com.relink.model.User;
import com.relink.model.UserRole;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class DonationRepositoryTest {

    @Autowired
    private DonationRepository donationRepository;

    @Autowired
    private UserRepository userRepository;

    @Test
    void savesAndQueriesDonationsByStatusCategoryCityAndDonor() {
        User donor = userRepository.saveAndFlush(
                new User("Kiran Rao", "kiran@donor.org", "$2a$10$hashvalueplaceholder", "9876543210", UserRole.DONOR)
        );

        Donation blankets = new Donation(
                "Woolen Blankets",
                "Heavy winter blankets",
                DonationCategory.BLANKETS,
                12,
                "pieces",
                DonationCondition.NEW,
                "45 Brigade Road",
                "Bengaluru",
                "560001",
                donor
        );
        Donation cancelledBooks = new Donation(
                "Story Books",
                "Children books",
                DonationCategory.BOOKS,
                20,
                "pieces",
                DonationCondition.GOOD,
                "45 Brigade Road",
                "Bengaluru",
                "560001",
                donor
        );
        cancelledBooks.setStatus(DonationStatus.CANCELLED);

        Donation savedBlankets = donationRepository.saveAndFlush(blankets);
        donationRepository.saveAndFlush(cancelledBooks);

        assertThat(savedBlankets.getId()).isNotNull();
        assertThat(savedBlankets.getCreatedAt()).isNotNull();
        assertThat(savedBlankets.getUpdatedAt()).isNotNull();
        assertThat(savedBlankets.getStatus()).isEqualTo(DonationStatus.AVAILABLE);

        List<Donation> available = donationRepository.findByStatusOrderByCreatedAtDesc(DonationStatus.AVAILABLE);
        assertThat(available).hasSize(1);
        assertThat(available.get(0).getTitle()).isEqualTo("Woolen Blankets");

        List<Donation> filtered = donationRepository.findByStatusAndCategoryAndCityIgnoreCaseOrderByCreatedAtDesc(
                DonationStatus.AVAILABLE, DonationCategory.BLANKETS, "bengaluru"
        );
        assertThat(filtered).hasSize(1);

        List<Donation> byDonor = donationRepository.findByDonorIdOrderByCreatedAtDesc(donor.getId());
        assertThat(byDonor).hasSize(2);
    }
}
