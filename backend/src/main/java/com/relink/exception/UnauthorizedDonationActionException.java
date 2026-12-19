package com.relink.exception;

/**
 * Thrown when an authenticated user attempts a donation action they are not permitted to perform.
 */
public class UnauthorizedDonationActionException extends RuntimeException {

    public UnauthorizedDonationActionException(String message) {
        super(message);
    }
}
