package com.relink.service;

import com.relink.dto.LoginRequest;
import com.relink.dto.LoginResponse;
import com.relink.dto.RegisterRequest;
import com.relink.dto.UserResponse;
import com.relink.exception.DuplicateEmailException;
import com.relink.exception.InvalidRoleException;
import com.relink.model.User;
import com.relink.model.UserRole;
import com.relink.repository.UserRepository;
import com.relink.security.JwtService;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/**
 * Handles user account registration and related business logic.
 */
@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public UserService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtService jwtService
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    /**
     * Registers a new user with a BCrypt-hashed password.
     *
     * @param request validated registration details
     * @return safe user response without the password
     * @throws DuplicateEmailException if the email is already registered
     */
    @Transactional
    public UserResponse register(RegisterRequest request) {
        if (request.role() == null || request.role() == UserRole.ADMIN) {
            throw new InvalidRoleException("ADMIN accounts cannot be created via public registration.");
        }

        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new DuplicateEmailException(normalizedEmail);
        }

        String hashedPassword = passwordEncoder.encode(request.password());
        String trimmedPhone = request.phoneNumber() != null ? request.phoneNumber().trim() : null;

        User user = new User(
                request.fullName().trim(),
                normalizedEmail,
                hashedPassword,
                trimmedPhone,
                request.role()
        );

        User savedUser = userRepository.save(user);
        return UserResponse.from(savedUser);
    }

    /**
     * Authenticates a user using email and password and issues a signed JWT.
     *
     * @param request login credentials
     * @return JWT token, expiration details, and safe user profile
     */
    public LoginResponse login(LoginRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);

        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(normalizedEmail, request.password())
        );

        User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));

        String token = jwtService.generateToken(user);
        return new LoginResponse(
                token,
                "Bearer",
                jwtService.getExpirationMs(),
                UserResponse.from(user)
        );
    }

    /**
     * Returns the safe profile for the currently authenticated user's email.
     *
     * @param email authenticated user's email
     * @return safe user response without password
     */
    @Transactional(readOnly = true)
    public UserResponse getByEmail(String email) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
        return UserResponse.from(user);
    }
}
