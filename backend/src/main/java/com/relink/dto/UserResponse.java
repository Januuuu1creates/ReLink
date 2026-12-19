package com.relink.dto;

import com.relink.model.User;
import com.relink.model.UserRole;

import java.time.LocalDateTime;

/**
 * Safe public user representation returned by API endpoints (never includes password).
 */
public record UserResponse(
        Long id,
        String fullName,
        String email,
        String phoneNumber,
        UserRole role,
        LocalDateTime createdAt
) {

    /**
     * Maps a persisted {@link User} entity to a {@link UserResponse}.
     *
     * @param user the persisted user entity
     * @return safe response DTO without password
     */
    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getPhoneNumber(),
                user.getRole(),
                user.getCreatedAt()
        );
    }
}
