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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class DonationIntegrationTest {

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
    void unauthenticatedRequestsToDonationsReturn401() throws Exception {
        mockMvc.perform(get("/api/donations"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/donations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void donorCreatesDiscoversAndUpdatesOwnDonationWhileOtherDonorAndNgoAreRestricted() throws Exception {
        String donor1Token = registerAndLogin("Donor One", "donor1@relink.org", "Password123!", UserRole.DONOR);
        String donor2Token = registerAndLogin("Donor Two", "donor2@relink.org", "Password123!", UserRole.DONOR);
        String ngoToken = registerAndLogin("Relief NGO", "ngo@relink.org", "Password123!", UserRole.NGO);
        String adminToken = createAdminAndLogin("Platform Admin", "admin@relink.org", "AdminPass123!");

        String createPayload = """
                {
                  "title": "Winter Sweaters",
                  "description": "15 clean wool sweaters for winter relief",
                  "category": "WINTER_CLOTHES",
                  "quantity": 15,
                  "unit": "pieces",
                  "condition": "GOOD",
                  "pickupAddress": "22 Park Avenue",
                  "city": "Delhi",
                  "postalCode": "110001"
                }
                """;

        // NGO cannot create donations (403 Forbidden)
        mockMvc.perform(post("/api/donations")
                        .header("Authorization", "Bearer " + ngoToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isForbidden());

        // DONOR 1 creates donation -> 201 Created, donor derived from JWT
        MvcResult createResult = mockMvc.perform(post("/api/donations")
                        .header("Authorization", "Bearer " + donor1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Winter Sweaters"))
                .andExpect(jsonPath("$.status").value("AVAILABLE"))
                .andExpect(jsonPath("$.donorName").value("Donor One"))
                .andExpect(jsonPath("$.donorEmail").doesNotExist())
                .andExpect(jsonPath("$.password").doesNotExist())
                .andReturn();

        Long donationId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

        // Authenticated NGO discovers available donations
        mockMvc.perform(get("/api/donations?category=WINTER_CLOTHES&city=Delhi")
                        .header("Authorization", "Bearer " + ngoToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(donationId))
                .andExpect(jsonPath("$[0].status").value("AVAILABLE"));

        // Authenticated user gets donation details
        mockMvc.perform(get("/api/donations/" + donationId)
                        .header("Authorization", "Bearer " + ngoToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(donationId));

        // Missing donation returns 404 Not Found
        mockMvc.perform(get("/api/donations/99999")
                        .header("Authorization", "Bearer " + ngoToken))
                .andExpect(status().isNotFound());

        // DONOR 1 lists own donations
        mockMvc.perform(get("/api/donations/my")
                        .header("Authorization", "Bearer " + donor1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(donationId));

        // DONOR 2 cannot update DONOR 1's donation (403 Forbidden)
        mockMvc.perform(patch("/api/donations/" + donationId + "/status")
                        .header("Authorization", "Bearer " + donor2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CANCELLED\"}"))
                .andExpect(status().isForbidden());

        // DONOR 1 updates own donation status
        mockMvc.perform(patch("/api/donations/" + donationId + "/status")
                        .header("Authorization", "Bearer " + donor1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"RESERVED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESERVED"));

        // ADMIN can update any donation status
        mockMvc.perform(patch("/api/donations/" + donationId + "/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DONATED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DONATED"));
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
