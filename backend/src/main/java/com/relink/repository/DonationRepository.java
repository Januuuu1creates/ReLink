package com.relink.repository;

import com.relink.model.Donation;
import com.relink.model.DonationCategory;
import com.relink.model.DonationStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA repository for {@link Donation} persistence and discovery queries.
 */
public interface DonationRepository extends JpaRepository<Donation, Long> {

    List<Donation> findByStatusOrderByCreatedAtDesc(DonationStatus status);

    List<Donation> findByStatusAndCategoryOrderByCreatedAtDesc(DonationStatus status, DonationCategory category);

    List<Donation> findByStatusAndCategoryInOrderByCreatedAtDesc(
            DonationStatus status,
            Collection<DonationCategory> categories
    );

    List<Donation> findByDonorIdAndStatusOrderByCreatedAtDesc(Long donorId, DonationStatus status);

    List<Donation> findByStatusAndCityIgnoreCaseOrderByCreatedAtDesc(DonationStatus status, String city);

    List<Donation> findByStatusAndCategoryAndCityIgnoreCaseOrderByCreatedAtDesc(
            DonationStatus status,
            DonationCategory category,
            String city
    );

    List<Donation> findByDonorIdOrderByCreatedAtDesc(Long donorId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM Donation d WHERE d.id = :id")
    Optional<Donation> findByIdForUpdate(@Param("id") Long id);
}
