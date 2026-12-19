package com.relink.controller;

import com.relink.config.SecurityConfig;
import com.relink.dto.RegisterRequest;
import com.relink.dto.UserResponse;
import com.relink.exception.DuplicateEmailException;
import com.relink.model.UserRole;
import com.relink.security.JwtService;
import com.relink.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UserController.class)
@Import(SecurityConfig.class)
class UserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @Test
    void registerReturns201CreatedWithoutPassword() throws Exception {
        UserResponse response = new UserResponse(
                1L,
                "Ravi Kumar",
                "ravi@ngo.org",
                "9123456780",
                UserRole.NGO,
                LocalDateTime.of(2026, 12, 19, 21, 0)
        );
        when(userService.register(any(RegisterRequest.class))).thenReturn(response);

        String payload = """
                {
                  "fullName": "Ravi Kumar",
                  "email": "ravi@ngo.org",
                  "password": "StrongPassword123",
                  "phoneNumber": "9123456780",
                  "role": "NGO"
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.fullName").value("Ravi Kumar"))
                .andExpect(jsonPath("$.email").value("ravi@ngo.org"))
                .andExpect(jsonPath("$.role").value("NGO"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void registerReturns409ConflictOnDuplicateEmail() throws Exception {
        when(userService.register(any(RegisterRequest.class)))
                .thenThrow(new DuplicateEmailException("ravi@ngo.org"));

        String payload = """
                {
                  "fullName": "Ravi Kumar",
                  "email": "ravi@ngo.org",
                  "password": "StrongPassword123",
                  "phoneNumber": "9123456780",
                  "role": "NGO"
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("An account with email 'ravi@ngo.org' already exists."));
    }

    @Test
    void registerReturns400BadRequestOnInvalidInput() throws Exception {
        String invalidPayload = """
                {
                  "fullName": "",
                  "email": "not-an-email",
                  "password": "123",
                  "role": "VOLUNTEER"
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidPayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.details.fullName").exists())
                .andExpect(jsonPath("$.details.email").exists())
                .andExpect(jsonPath("$.details.password").exists());
    }

    @Test
    void registerRejectsAdminSelfRegistration() throws Exception {
        String adminPayload = """
                {
                  "fullName": "Unauthorized Admin",
                  "email": "attacker@relink.org",
                  "password": "StrongPassword123",
                  "phoneNumber": "9123456780",
                  "role": "ADMIN"
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(adminPayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.details.role").value("Public registration only allows DONOR, NGO, or VOLUNTEER roles"));

        verify(userService, never()).register(any(RegisterRequest.class));
    }
}
