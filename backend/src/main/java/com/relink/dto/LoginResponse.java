package com.relink.dto;

/**
 * Response payload returned upon successful authentication.
 * Contains the JWT, token type, expiration in milliseconds, and safe user details.
 */
public record LoginResponse(
        String token,
        String tokenType,
        long expiresIn,
        UserResponse user
) {
}
