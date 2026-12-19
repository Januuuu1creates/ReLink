package com.relink.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.relink.model.User;
import com.relink.model.UserRole;
import com.relink.repository.DonationAllocationRepository;
import com.relink.repository.DonationRepository;
import com.relink.repository.ResourceRequestRepository;
import com.relink.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class MatchingIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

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
    void unauthenticatedAndVolunteerRequestsAreRejected() throws Exception {
        mockMvc.perform(get("/api/matches"))
                .andExpect(status().isUnauthorized());

        String volunteerToken = registerAndLogin("Vol", "vol@relink.org", "Password123!", UserRole.VOLUNTEER);
        mockMvc.perform(get("/api/matches")
                        .header("Authorization", "Bearer " + volunteerToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void matchingEndpointsEnforceOwnershipAndReturnScoredRecommendationsWithoutMutatingState() throws Exception {
        String donor1Token = registerAndLogin("Donor One", "donor1@relink.org", "Password123!", UserRole.DONOR);
        String donor2Token = registerAndLogin("Donor Two", "donor2@relink.org", "Password123!", UserRole.DONOR);
        String ngo1Token = registerAndLogin("NGO One", "ngo1@relink.org", "Password123!", UserRole.NGO);
        String ngo2Token = registerAndLogin("NGO Two", "ngo2@relink.org", "Password123!", UserRole.NGO);
        String adminToken = createAdminAndLogin("Admin", "admin@relink.org", "AdminPass123!");

        // Donor 1 creates 20 BLANKETS in Delhi
        Long donationId = createDonation(donor1Token, "Warm Blankets", "BLANKETS", 20, "Delhi");

        // NGO 1 creates CRITICAL BLANKETS request in Delhi (should score higher) and a BOOKS request (incompatible)
        Long blanketsReqId = createRequest(ngo1Token, "Urgent Blankets", "BLANKETS", 20, "CRITICAL", "Delhi");
        createRequest(ngo1Token, "School Books", "BOOKS", 20, "HIGH", "Delhi");

        // NGO 2 creates LOW BLANKETS request in Mumbai (lower score than NGO 1's Delhi CRITICAL request)
        Long mumbaiReqId = createRequest(ngo2Token, "Mumbai Blankets", "BLANKETS", 30, "LOW", "Mumbai");

        // Donor 1 gets matches for their donation -> sorted highest score first, BOOKS excluded
        mockMvc.perform(get("/api/matches/donation/" + donationId)
                        .header("Authorization", "Bearer " + donor1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].requestId").value(blanketsReqId))
                .andExpect(jsonPath("$[0].suggestedFulfillableQuantity").value(20))
                .andExpect(jsonPath("$[1].requestId").value(mumbaiReqId))
                .andExpect(jsonPath("$[1].suggestedFulfillableQuantity").value(20));

        // Donor 1 GET /api/matches returns same recommendations
        mockMvc.perform(get("/api/matches")
                        .header("Authorization", "Bearer " + donor1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        // Donor 2 cannot access Donor 1's donation matches (403 Forbidden)
        mockMvc.perform(get("/api/matches/donation/" + donationId)
                        .header("Authorization", "Bearer " + donor2Token))
                .andExpect(status().isForbidden());

        // NGO 1 gets matches for their BLANKETS request
        mockMvc.perform(get("/api/matches/request/" + blanketsReqId)
                        .header("Authorization", "Bearer " + ngo1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].donationId").value(donationId));

        // NGO 2 cannot access NGO 1's request matches (403 Forbidden)
        mockMvc.perform(get("/api/matches/request/" + blanketsReqId)
                        .header("Authorization", "Bearer " + ngo2Token))
                .andExpect(status().isForbidden());

        // ADMIN can inspect all matches
        mockMvc.perform(get("/api/matches")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        // Verify donation and request statuses were NOT mutated by matching
        mockMvc.perform(get("/api/donations/" + donationId)
                        .header("Authorization", "Bearer " + donor1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AVAILABLE"));

        mockMvc.perform(get("/api/requests/" + blanketsReqId)
                        .header("Authorization", "Bearer " + ngo1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OPEN"));

        // Missing IDs return 404 Not Found
        mockMvc.perform(get("/api/matches/donation/99999")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/matches/request/99999")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound());
    }

    private Long createDonation(String token, String title, String category, int qty, String city) throws Exception {
        String body = """
                {
                  "title": "%s",
                  "description": "Clean winter relief items",
                  "category": "%s",
                  "quantity": %d,
                  "unit": "pieces",
                  "condition": "GOOD",
                  "pickupAddress": "10 Main St",
                  "city": "%s",
                  "postalCode": "110001"
                }
                """.formatted(title, category, qty, city);

        MvcResult result = mockMvc.perform(post("/api/donations")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private Long createRequest(
            String token, String title, String category, int qty, String urgency, String city
    ) throws Exception {
        String body = """
                {
                  "title": "%s",
                  "description": "Needed for winter shelter",
                  "category": "%s",
                  "quantity": %d,
                  "unit": "pieces",
                  "urgency": "%s",
                  "deliveryAddress": "20 Shelter Rd",
                  "city": "%s",
                  "postalCode": "110002"
                }
                """.formatted(title, category, qty, urgency, city);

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

        return loginAndGetToken(email, password);
    }

    private String createAdminAndLogin(String name, String email, String password) throws Exception {
        User admin = new User(name, email, passwordEncoder.encode(password), null, UserRole.ADMIN);
        userRepository.saveAndFlush(admin);
        return loginAndGetToken(email, password);
    }

    private String loginAndGetToken(String email, String password) throws Exception {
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
