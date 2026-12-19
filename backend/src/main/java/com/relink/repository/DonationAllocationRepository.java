package com.relink.repository;

import com.relink.model.AllocationStatus;
import com.relink.model.DonationAllocation;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA repository for {@link DonationAllocation} persistence and concurrency-safe lookups.
 */
public interface DonationAllocationRepository extends JpaRepository<DonationAllocation, Long> {

    boolean existsByDonationIdAndResourceRequestIdAndStatusIn(
            Long donationId,
            Long resourceRequestId,
            Collection<AllocationStatus> statuses
    );

    List<DonationAllocation> findByDonorIdOrderByCreatedAtDesc(Long donorId);

    List<DonationAllocation> findByNgoIdOrderByCreatedAtDesc(Long ngoId);

    List<DonationAllocation> findAllByOrderByCreatedAtDesc();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM DonationAllocation a WHERE a.id = :id")
    Optional<DonationAllocation> findByIdForUpdate(@Param("id") Long id);
}
