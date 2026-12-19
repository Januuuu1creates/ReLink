package com.relink.exception;

/**
 * Thrown when a state transition is invalid for the current resource request status.
 */
public class InvalidRequestStateException extends RuntimeException {

    public InvalidRequestStateException(String message) {
        super(message);
    }
}
