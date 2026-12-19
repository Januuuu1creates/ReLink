package com.relink.exception;

/**
 * Thrown when an authenticated user attempts an allocation operation they are not authorized for.
 */
public class UnauthorizedAllocationActionException extends RuntimeException {

    public UnauthorizedAllocationActionException(String message) {
        super(message);
    }
}
