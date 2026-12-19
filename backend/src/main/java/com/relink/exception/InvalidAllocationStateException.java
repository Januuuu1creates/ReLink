package com.relink.exception;

/**
 * Thrown when an allocation request or state transition violates business or lifecycle rules.
 */
public class InvalidAllocationStateException extends RuntimeException {

    public InvalidAllocationStateException(String message) {
        super(message);
    }
}
