
package com.relink.repository;

import com.relink.model.DonationCategory;
import com.relink.model.RequestStatus;
import com.relink.model.RequestUrgency;
import com.relink.model.ResourceRequest;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA repository for ResourceRequest persistence and discovery queries.
 */
public interface ResourceRequestRepository extends JpaRepository<ResourceRequest, Long> {

    List<ResourceRequest> findByStatusOrderByCreatedAtDesc(RequestStatus status);

    List<ResourceRequest> findByStatusAndCategoryOrderByCreatedAtAsc(
            RequestStatus status, DonationCategory category
    );

    List<ResourceRequest> findByStatusAndCategoryInOrderByCreatedAtAsc(
            RequestStatus status,
            Collection<DonationCategory> categories
    );

    List<ResourceRequest> findByNgoIdAndStatusOrderByCreatedAtAsc(
            Long ngoId, RequestStatus status
    );

    // Matches requests across multiple statuses.
    List<ResourceRequest> findByStatusInOrderByCreatedAtDesc(
            Collection<RequestStatus> statuses
    );

    List<ResourceRequest> findByStatusInAndCategoryOrderByCreatedAtAsc(
            Collection<RequestStatus> statuses,
            DonationCategory category
    );

    List<ResourceRequest> findByStatusInAndCategoryInOrderByCreatedAtAsc(
            Collection<RequestStatus> statuses,
            Collection<DonationCategory> categories
    );

    List<ResourceRequest> findByNgoIdAndStatusInOrderByCreatedAtAsc(
            Long ngoId,
            Collection<RequestStatus> statuses
    );

    List<ResourceRequest> findByStatusAndCategoryOrderByCreatedAtDesc(
            RequestStatus status, DonationCategory category
    );

    List<ResourceRequest> findByStatusAndCityIgnoreCaseOrderByCreatedAtDesc(
            RequestStatus status, String city
    );

    List<ResourceRequest> findByStatusAndUrgencyOrderByCreatedAtDesc(
            RequestStatus status, RequestUrgency urgency
    );

    List<ResourceRequest> findByNgoIdOrderByCreatedAtDesc(Long ngoId);

    @Query("""
            SELECT r FROM ResourceRequest r
            WHERE r.status = :status
              AND (:category IS NULL OR r.category = :category)
              AND (:city IS NULL OR LOWER(r.city) = LOWER(:city))
              AND (:urgency IS NULL OR r.urgency = :urgency)
            ORDER BY r.createdAt DESC
            """)
    List<ResourceRequest> findFilteredRequests(
            @Param("status") RequestStatus status,
            @Param("category") DonationCategory category,
            @Param("city") String city,
            @Param("urgency") RequestUrgency urgency
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM ResourceRequest r WHERE r.id = :id")
    Optional<ResourceRequest> findByIdForUpdate(@Param("id") Long id);
}
