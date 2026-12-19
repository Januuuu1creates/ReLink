package com.relink.exception;

/**
 * Thrown when a restricted or non-public role (such as ADMIN) is requested during public registration.
 */
public class InvalidRoleException extends RuntimeException {

    public InvalidRoleException(String message) {
        super(message);
    }
}
