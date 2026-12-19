package com.relink.exception;

/**
 * Thrown when an authenticated user attempts a resource request action they are not permitted to perform.
 */
public class UnauthorizedRequestActionException extends RuntimeException {

    public UnauthorizedRequestActionException(String message) {
        super(message);
    }
}
