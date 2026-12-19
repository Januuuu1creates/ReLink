package com.relink.controller;

import com.relink.dto.AllocationResponse;
import com.relink.dto.CreateAllocationRequest;
import com.relink.dto.UpdateAllocationStatusRequest;
import com.relink.model.AllocationStatus;
import com.relink.model.Donation;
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
import com.relink.service.AllocationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class AllocationConcurrencyAuditTest {

    @Autowired
    private AllocationService allocationService;

    @Autowired
    private DonationAllocationRepository allocationRepository;

    @Autowired
    private DonationRepository donationRepository;

    @Autowired
    private ResourceRequestRepository resourceRequestRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private User donor;
    private User ngo;

    @BeforeEach
    void setUp() {
        allocationRepository.deleteAll();
        resourceRequestRepository.deleteAll();
        donationRepository.deleteAll();
        userRepository.deleteAll();

        donor = userRepository.saveAndFlush(new User(
                "Audit Donor", "audit-donor@relink.org", passwordEncoder.encode("Pass1234!"), null, UserRole.DONOR
        ));
        ngo = userRepository.saveAndFlush(new User(
                "Audit NGO", "audit-ngo@relink.org", passwordEncoder.encode("Pass1234!"), null, UserRole.NGO
        ));
    }

    @Test
    void simultaneousDuplicateAllocationCreationAllowsOnlyOneActiveRecord() throws Exception {
        Donation donation = saveDonation(20);
        ResourceRequest request = saveRequest(15);

        List<Boolean> outcomes = runConcurrently(
                () -> {
                    allocationService.createAllocation(
                            new CreateAllocationRequest(donation.getId(), request.getId(), 5),
                            ngo.getEmail()
                    );
                    return true;
                },
                () -> {
                    allocationService.createAllocation(
                            new CreateAllocationRequest(donation.getId(), request.getId(), 5),
                            ngo.getEmail()
                    );
                    return true;
                }
        );

        assertThat(outcomes).containsExactlyInAnyOrder(true, false);
        assertThat(allocationRepository.findAll()).hasSize(1);
    }

    @Test
    void simultaneousCancellationsRestoreQuantitiesExactlyOnce() throws Exception {
        Donation donation = saveDonation(10);
        ResourceRequest request = saveRequest(10);

        AllocationResponse created = allocationService.createAllocation(
                new CreateAllocationRequest(donation.getId(), request.getId(), 10),
                ngo.getEmail()
        );
        allocationService.acceptAllocation(created.id(), donor.getEmail());
        allocationService.updateAllocationStatus(
                created.id(),
                new UpdateAllocationStatusRequest(AllocationStatus.PICKUP_SCHEDULED),
                donor.getEmail()
        );

        List<Boolean> outcomes = runConcurrently(
                () -> {
                    allocationService.updateAllocationStatus(
                            created.id(),
                            new UpdateAllocationStatusRequest(AllocationStatus.CANCELLED),
                            donor.getEmail()
                    );
                    return true;
                },
                () -> {
                    allocationService.updateAllocationStatus(
                            created.id(),
                            new UpdateAllocationStatusRequest(AllocationStatus.CANCELLED),
                            ngo.getEmail()
                    );
                    return true;
                }
        );

        assertThat(outcomes).containsExactlyInAnyOrder(true, false);
        Donation refreshedDonation = donationRepository.findById(donation.getId()).orElseThrow();
        ResourceRequest refreshedRequest = resourceRequestRepository.findById(request.getId()).orElseThrow();
        assertThat(refreshedDonation.getQuantity()).isEqualTo(10);
        assertThat(refreshedDonation.getStatus()).isEqualTo(DonationStatus.AVAILABLE);
        assertThat(refreshedRequest.getQuantity()).isEqualTo(10);
    }

    @Test
    void concurrentAcceptanceCannotOverAllocateRequestQuantity() throws Exception {
        Donation donation1 = saveDonation(10);
        Donation donation2 = saveDonation(10);
        ResourceRequest request = saveRequest(10);

        AllocationResponse alloc1 = allocationService.createAllocation(
                new CreateAllocationRequest(donation1.getId(), request.getId(), 6),
                ngo.getEmail()
        );
        AllocationResponse alloc2 = allocationService.createAllocation(
                new CreateAllocationRequest(donation2.getId(), request.getId(), 6),
                ngo.getEmail()
        );

        List<Boolean> outcomes = runConcurrently(
                () -> {
                    allocationService.acceptAllocation(alloc1.id(), donor.getEmail());
                    return true;
                },
                () -> {
                    allocationService.acceptAllocation(alloc2.id(), donor.getEmail());
                    return true;
                }
        );

        assertThat(outcomes).containsExactlyInAnyOrder(true, false);
        ResourceRequest refreshedRequest = resourceRequestRepository.findById(request.getId()).orElseThrow();
        assertThat(refreshedRequest.getQuantity()).isEqualTo(4);
        assertThat(refreshedRequest.getStatus()).isEqualTo(RequestStatus.PARTIALLY_FULFILLED);
    }

    @Test
    void pendingCancellationLeavesQuantitiesUnchangedAndDeliveredMarksExhaustedDonationDonated() {
        Donation donation = saveDonation(10);
        ResourceRequest request = saveRequest(10);

        AllocationResponse pending = allocationService.createAllocation(
                new CreateAllocationRequest(donation.getId(), request.getId(), 10),
                ngo.getEmail()
        );
        allocationService.updateAllocationStatus(
                pending.id(),
                new UpdateAllocationStatusRequest(AllocationStatus.CANCELLED),
                ngo.getEmail()
        );

        assertThat(donationRepository.findById(donation.getId()).orElseThrow().getQuantity()).isEqualTo(10);
        assertThat(resourceRequestRepository.findById(request.getId()).orElseThrow().getQuantity()).isEqualTo(10);

        AllocationResponse alloc = allocationService.createAllocation(
                new CreateAllocationRequest(donation.getId(), request.getId(), 10),
                ngo.getEmail()
        );
        allocationService.acceptAllocation(alloc.id(), donor.getEmail());
        allocationService.updateAllocationStatus(
                alloc.id(), new UpdateAllocationStatusRequest(AllocationStatus.PICKUP_SCHEDULED), donor.getEmail()
        );
        allocationService.updateAllocationStatus(
                alloc.id(), new UpdateAllocationStatusRequest(AllocationStatus.IN_TRANSIT), donor.getEmail()
        );
        allocationService.updateAllocationStatus(
                alloc.id(), new UpdateAllocationStatusRequest(AllocationStatus.DELIVERED), ngo.getEmail()
        );

        Donation deliveredDonation = donationRepository.findById(donation.getId()).orElseThrow();
        ResourceRequest fulfilledRequest = resourceRequestRepository.findById(request.getId()).orElseThrow();
        assertThat(deliveredDonation.getQuantity()).isZero();
        assertThat(deliveredDonation.getStatus()).isEqualTo(DonationStatus.DONATED);
        assertThat(fulfilledRequest.getQuantity()).isZero();
        assertThat(fulfilledRequest.getStatus()).isEqualTo(RequestStatus.FULFILLED);
    }

    private Donation saveDonation(int qty) {
        return donationRepository.saveAndFlush(new Donation(
                "Winter Blankets", "Warm blankets", DonationCategory.BLANKETS, qty, "pieces",
                DonationCondition.NEW, "10 Main St", "Delhi", "110001", donor
        ));
    }

    private ResourceRequest saveRequest(int qty) {
        return resourceRequestRepository.saveAndFlush(new ResourceRequest(
                "Blankets Needed", "Urgent winter shelter need", DonationCategory.BLANKETS, qty, "pieces",
                RequestUrgency.CRITICAL, null, "20 Shelter Rd", "Delhi", "110002", ngo
        ));
    }

    private List<Boolean> runConcurrently(Callable<Boolean> task1, Callable<Boolean> task2) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        Callable<Boolean> wrapped1 = () -> {
            ready.countDown();
            start.await();
            try {
                return task1.call();
            } catch (Exception ex) {
                return false;
            }
        };
        Callable<Boolean> wrapped2 = () -> {
            ready.countDown();
            start.await();
            try {
                return task2.call();
            } catch (Exception ex) {
                return false;
            }
        };

        Future<Boolean> f1 = pool.submit(wrapped1);
        Future<Boolean> f2 = pool.submit(wrapped2);
        ready.await();
        start.countDown();

        List<Boolean> outcomes = new ArrayList<>();
        outcomes.add(f1.get());
        outcomes.add(f2.get());
        pool.shutdown();
        return outcomes;
    }
}
