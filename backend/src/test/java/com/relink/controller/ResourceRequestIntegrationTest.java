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
class ResourceRequestIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DonationAllocationRepository allocationRepository;

    @Autowired
    private ResourceRequestRepository resourceRequestRepository;

    @Autowired
    private DonationRepository donationRepository;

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
    void unauthenticatedRequestsReturn401() throws Exception {
        mockMvc.perform(get("/api/requests"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void ngoPublishesDonorDiscoversAndOnlyOwnerOrAdminCanCancel() throws Exception {
        String ngo1Token = registerAndLogin("Care Shelter", "ngo1@relink.org", "Password123!", UserRole.NGO);
        String ngo2Token = registerAndLogin("Other NGO", "ngo2@relink.org", "Password123!", UserRole.NGO);
        String donorToken = registerAndLogin("Kind Donor", "donor@relink.org", "Password123!", UserRole.DONOR);
        String adminToken = createAdminAndLogin("Admin", "admin@relink.org", "AdminPass123!");

        String createPayload = """
                {
                  "title": "Winter Blankets for Shelter",
                  "description": "40 warm blankets needed urgently",
                  "category": "BLANKETS",
                  "quantity": 40,
                  "unit": "pieces",
                  "urgency": "CRITICAL",
                  "deliveryAddress": "5 Station Road",
                  "city": "Dehradun",
                  "postalCode": "248001"
                }
                """;

        // DONOR cannot create NGO resource requests (403 Forbidden)
        mockMvc.perform(post("/api/requests")
                        .header("Authorization", "Bearer " + donorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isForbidden());

        // NGO 1 creates request -> 201 Created
        MvcResult createResult = mockMvc.perform(post("/api/requests")
                        .header("Authorization", "Bearer " + ngo1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.urgency").value("CRITICAL"))
                .andExpect(jsonPath("$.ngoName").value("Care Shelter"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andReturn();

        Long requestId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

        // DONOR discovers open requests with filters
        mockMvc.perform(get("/api/requests?category=BLANKETS&city=Dehradun&urgency=CRITICAL")
                        .header("Authorization", "Bearer " + donorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(requestId))
                .andExpect(jsonPath("$[0].status").value("OPEN"));

        // View request details
        mockMvc.perform(get("/api/requests/" + requestId)
                        .header("Authorization", "Bearer " + donorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(requestId));

        // NGO 1 lists own requests
        mockMvc.perform(get("/api/requests/my")
                        .header("Authorization", "Bearer " + ngo1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(requestId));

        // NGO 2 cannot cancel NGO 1's request (403 Forbidden)
        mockMvc.perform(patch("/api/requests/" + requestId + "/cancel")
                        .header("Authorization", "Bearer " + ngo2Token))
                .andExpect(status().isForbidden());

        // NGO 1 cancels own request -> 200 OK
        mockMvc.perform(patch("/api/requests/" + requestId + "/cancel")
                        .header("Authorization", "Bearer " + ngo1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        // Re-cancelling a non-OPEN request returns 400 Bad Request
        mockMvc.perform(patch("/api/requests/" + requestId + "/cancel")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest());

        // Missing request returns 404 Not Found
        mockMvc.perform(get("/api/requests/99999")
                        .header("Authorization", "Bearer " + donorToken))
                .andExpect(status().isNotFound());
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
