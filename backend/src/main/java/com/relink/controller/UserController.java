package com.relink.controller;

import com.relink.dto.LoginRequest;
import com.relink.dto.LoginResponse;
import com.relink.dto.RegisterRequest;
import com.relink.dto.UserResponse;
import com.relink.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for user registration, login, and authenticated profile endpoints.
 */
@RestController
@RequestMapping("/api/auth")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    /**
     * Registers a new user account and returns the created profile without the password.
     *
     * @param request registration payload
     * @return HTTP 201 Created with the registered user's safe details
     */
    @PostMapping("/register")
    public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterRequest request) {
        UserResponse created = userService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /**
     * Authenticates a user and returns a JWT token along with safe user details.
     *
     * @param request login credentials
     * @return HTTP 200 OK with JWT and user details, or 401 Unauthorized if invalid
     */
    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(userService.login(request));
    }

    /**
     * Returns the currently authenticated user's profile.
     *
     * @param authentication Spring Security authentication principal
     * @return HTTP 200 OK with safe user details
     */
    @GetMapping("/me")
    public ResponseEntity<UserResponse> getCurrentUser(Authentication authentication) {
        return ResponseEntity.ok(userService.getByEmail(authentication.getName()));
    }
}
