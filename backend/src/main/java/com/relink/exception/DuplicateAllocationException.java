package com.relink.exception;

/**
 * Thrown when an active allocation already exists for the same donation and resource request,
 * or when concurrent acceptance detects insufficient remaining quantity.
 */
public class DuplicateAllocationException extends RuntimeException {

    public DuplicateAllocationException(String message) {
        super(message);
    }
}
