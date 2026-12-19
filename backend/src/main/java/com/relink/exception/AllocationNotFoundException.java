package com.relink.exception;

/**
 * Thrown when a requested donation allocation cannot be found by its identifier.
 */
public class AllocationNotFoundException extends RuntimeException {

    public AllocationNotFoundException(Long id) {
        super("Allocation not found with id: " + id);
    }
}
