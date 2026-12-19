package com.relink.exception;

/**
 * Thrown when attempting to register with an email address that already exists.
 */
public class DuplicateEmailException extends RuntimeException {

    public DuplicateEmailException(String email) {
        super("An account with email '" + email + "' already exists.");
    }
}
