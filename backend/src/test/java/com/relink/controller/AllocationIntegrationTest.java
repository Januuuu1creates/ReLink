package com.relink.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.relink.dto.CreateAllocationRequest;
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
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AllocationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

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

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        allocationRepository.deleteAll();
        resourceRequestRepository.deleteAll();
        donationRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void allocationWorkflowSecurityAndValidation() throws Exception {
        String donor1Token = registerAndLogin("Donor One", "donor1@relink.org", "Password123!", UserRole.DONOR);
        String donor2Token = registerAndLogin("Donor Two", "donor2@relink.org", "Password123!", UserRole.DONOR);
        String ngo1Token = registerAndLogin("NGO One", "ngo1@relink.org", "Password123!", UserRole.NGO);
        String ngo2Token = registerAndLogin("NGO Two", "ngo2@relink.org", "Password123!", UserRole.NGO);
        String volunteerToken = registerAndLogin("Vol", "vol@relink.org", "Password123!", UserRole.VOLUNTEER);

        Long donationId = createDonation(donor1Token, "Blankets", "BLANKETS", 20, "pieces");
        Long req1Id = createRequest(ngo1Token, "Need Blankets", "BLANKETS", 15, "pieces");
        Long req2Id = createRequest(ngo2Token, "Other NGO Blankets", "BLANKETS", 10, "pieces");
        Long wrongCatReqId = createRequest(ngo1Token, "Books", "BOOKS", 10, "pieces");
        Long wrongUnitReqId = createRequest(ngo1Token, "Blankets Kg", "BLANKETS", 10, "kg");

        // 1. Unauthenticated -> 401
        mockMvc.perform(get("/api/allocations/my"))
                .andExpect(status().isUnauthorized());

        // 2. Volunteer -> 403
        mockMvc.perform(get("/api/allocations/my")
                        .header("Authorization", "Bearer " + volunteerToken))
                .andExpect(status().isForbidden());

        // 3. Donor cannot create allocation -> 403
        mockMvc.perform(post("/api/allocations")
                        .header("Authorization", "Bearer " + donor1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(allocBody(donationId, req1Id, 5)))
                .andExpect(status().isForbidden());

        // 4. NGO cannot use another NGO's request -> 403
        mockMvc.perform(post("/api/allocations")
                        .header("Authorization", "Bearer " + ngo1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(allocBody(donationId, req2Id, 5)))
                .andExpect(status().isForbidden());

        // 5. Category mismatch -> 400
        mockMvc.perform(post("/api/allocations")
                        .header("Authorization", "Bearer " + ngo1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(allocBody(donationId, wrongCatReqId, 5)))
                .andExpect(status().isBadRequest());

        // 6. Unit mismatch -> 400
        mockMvc.perform(post("/api/allocations")
                        .header("Authorization", "Bearer " + ngo1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(allocBody(donationId, wrongUnitReqId, 5)))
                .andExpect(status().isBadRequest());

        // 7. Zero / negative quantity -> 400
        mockMvc.perform(post("/api/allocations")
                        .header("Authorization", "Bearer " + ngo1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(allocBody(donationId, req1Id, 0)))
                .andExpect(status().isBadRequest());

        // 8. Quantity > outstanding request (15) -> 400
        mockMvc.perform(post("/api/allocations")
                        .header("Authorization", "Bearer " + ngo1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(allocBody(donationId, req1Id, 18)))
                .andExpect(status().isBadRequest());

        // 9. Successful NGO allocation request -> 201 Created, safe response
        MvcResult createResult = mockMvc.perform(post("/api/allocations")
                        .header("Authorization", "Bearer " + ngo1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(allocBody(donationId, req1Id, 10)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.allocatedQuantity").value(10))
                .andExpect(jsonPath("$.donorEmail").doesNotExist())
                .andExpect(jsonPath("$.ngoEmail").doesNotExist())
                .andExpect(jsonPath("$.pickupAddress").doesNotExist())
                .andReturn();
        Long allocId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

        // 10. Duplicate active allocation -> 409 Conflict
        mockMvc.perform(post("/api/allocations")
                        .header("Authorization", "Bearer " + ngo1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(allocBody(donationId, req1Id, 5)))
                .andExpect(status().isConflict());

        // 11. NGO cannot accept -> 403
        mockMvc.perform(patch("/api/allocations/" + allocId + "/accept")
                        .header("Authorization", "Bearer " + ngo1Token))
                .andExpect(status().isForbidden());

        // 12. Another donor cannot accept -> 403
        mockMvc.perform(patch("/api/allocations/" + allocId + "/accept")
                        .header("Authorization", "Bearer " + donor2Token))
                .andExpect(status().isForbidden());

        // 13. Donor accepts allocation -> 200 OK, quantities updated
        mockMvc.perform(patch("/api/allocations/" + allocId + "/accept")
                        .header("Authorization", "Bearer " + donor1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));

        // Verify donation quantity became 10 (AVAILABLE) and request quantity became 5 (PARTIALLY_FULFILLED)
        mockMvc.perform(get("/api/donations/" + donationId)
                        .header("Authorization", "Bearer " + donor1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(10))
                .andExpect(jsonPath("$.status").value("AVAILABLE"));

        mockMvc.perform(get("/api/requests/" + req1Id)
                        .header("Authorization", "Bearer " + ngo1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(5))
                .andExpect(jsonPath("$.status").value("PARTIALLY_FULFILLED"));

        // 14. Accepted allocation cannot be accepted twice or rejected -> 400
        mockMvc.perform(patch("/api/allocations/" + allocId + "/accept")
                        .header("Authorization", "Bearer " + donor1Token))
                .andExpect(status().isBadRequest());
        mockMvc.perform(patch("/api/allocations/" + allocId + "/reject")
                        .header("Authorization", "Bearer " + donor1Token))
                .andExpect(status().isBadRequest());

        // 15. Valid status transitions: ACCEPTED -> PICKUP_SCHEDULED -> IN_TRANSIT -> DELIVERED
        mockMvc.perform(patch("/api/allocations/" + allocId + "/status")
                        .header("Authorization", "Bearer " + donor1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"PICKUP_SCHEDULED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PICKUP_SCHEDULED"));

        // Invalid jump PICKUP_SCHEDULED -> DELIVERED -> 400
        mockMvc.perform(patch("/api/allocations/" + allocId + "/status")
                        .header("Authorization", "Bearer " + donor1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DELIVERED\"}"))
                .andExpect(status().isBadRequest());

        // 16. Donor rejects another PENDING allocation without modifying quantities
        MvcResult alloc2Result = mockMvc.perform(post("/api/allocations")
                        .header("Authorization", "Bearer " + ngo2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(allocBody(donationId, req2Id, 5)))
                .andExpect(status().isCreated())
                .andReturn();
        Long alloc2Id = objectMapper.readTree(alloc2Result.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(patch("/api/allocations/" + alloc2Id + "/reject")
                        .header("Authorization", "Bearer " + donor1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));

        // Rejected allocation cannot be accepted
        mockMvc.perform(patch("/api/allocations/" + alloc2Id + "/accept")
                        .header("Authorization", "Bearer " + donor1Token))
                .andExpect(status().isBadRequest());

        // Donation quantity remains 10
        mockMvc.perform(get("/api/donations/" + donationId)
                        .header("Authorization", "Bearer " + donor1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(10));

        // 17. Missing allocation -> 404
        mockMvc.perform(get("/api/allocations/99999")
                        .header("Authorization", "Bearer " + donor1Token))
                .andExpect(status().isNotFound());
    }

    @Test
    void concurrentAcceptancePreventsOverAllocation() throws Exception {
        String donorToken = registerAndLogin("Donor", "cdonor@relink.org", "Password123!", UserRole.DONOR);
        String ngo1Token = registerAndLogin("NGO 1", "cngo1@relink.org", "Password123!", UserRole.NGO);
        String ngo2Token = registerAndLogin("NGO 2", "cngo2@relink.org", "Password123!", UserRole.NGO);

        Long donationId = createDonation(donorToken, "Winter Coats", "JACKETS", 10, "pieces");
        Long req1Id = createRequest(ngo1Token, "Coats Req 1", "JACKETS", 6, "pieces");
        Long req2Id = createRequest(ngo2Token, "Coats Req 2", "JACKETS", 6, "pieces");

        Long alloc1Id = allocationService
                .createAllocation(new CreateAllocationRequest(donationId, req1Id, 6), "cngo1@relink.org")
                .id();
        Long alloc2Id = allocationService
                .createAllocation(new CreateAllocationRequest(donationId, req2Id, 6), "cngo2@relink.org")
                .id();

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        Callable<Boolean> accept1 = () -> {
            ready.countDown();
            start.await();
            try {
                allocationService.acceptAllocation(alloc1Id, "cdonor@relink.org");
                return true;
            } catch (Exception ex) {
                return false;
            }
        };
        Callable<Boolean> accept2 = () -> {
            ready.countDown();
            start.await();
            try {
                allocationService.acceptAllocation(alloc2Id, "cdonor@relink.org");
                return true;
            } catch (Exception ex) {
                return false;
            }
        };

        Future<Boolean> f1 = pool.submit(accept1);
        Future<Boolean> f2 = pool.submit(accept2);
        ready.await();
        start.countDown();

        List<Boolean> outcomes = new ArrayList<>();
        outcomes.add(f1.get());
        outcomes.add(f2.get());
        pool.shutdown();

        // Exactly one succeeds, one fails — never over-allocates
        assertThat(outcomes).containsExactlyInAnyOrder(true, false);
        assertThat(donationRepository.findById(donationId).orElseThrow().getQuantity()).isEqualTo(4);
    }

    private String allocBody(Long donationId, Long requestId, int qty) {
        return """
                {
                  "donationId": %d,
                  "requestId": %d,
                  "allocatedQuantity": %d
                }
                """.formatted(donationId, requestId, qty);
    }

    private Long createDonation(String token, String title, String category, int qty, String unit) throws Exception {
        String body = """
                {
                  "title": "%s",
                  "description": "Winter relief items",
                  "category": "%s",
                  "quantity": %d,
                  "unit": "%s",
                  "condition": "GOOD",
                  "pickupAddress": "10 Main St",
                  "city": "Delhi",
                  "postalCode": "110001"
                }
                """.formatted(title, category, qty, unit);

        MvcResult result = mockMvc.perform(post("/api/donations")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private Long createRequest(String token, String title, String category, int qty, String unit) throws Exception {
        String body = """
                {
                  "title": "%s",
                  "description": "Needed for shelter",
                  "category": "%s",
                  "quantity": %d,
                  "unit": "%s",
                  "urgency": "HIGH",
                  "deliveryAddress": "20 Shelter Rd",
                  "city": "Delhi",
                  "postalCode": "110002"
                }
                """.formatted(title, category, qty, unit);

        MvcResult result = mockMvc.perform(post("/api/requests")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private String registerAndLogin(String name, String email, String password, UserRole role) throws Exception {
        String registerBody = """
                {
                  "fullName": "%s",
                  "email": "%s",
                  "password": "%s",
                  "role": "%s"
                }
                """.formatted(name, email, password, role.name());

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody))
                .andExpect(status().isCreated());

        String loginBody = """
                {
                  "email": "%s",
                  "password": "%s"
                }
                """.formatted(email, password);

        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("token").asText();
    }
}
