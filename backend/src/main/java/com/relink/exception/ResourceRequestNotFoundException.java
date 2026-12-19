package com.relink.exception;

/**
 * Thrown when a requested resource request cannot be found by its identifier.
 */
public class ResourceRequestNotFoundException extends RuntimeException {

    public ResourceRequestNotFoundException(Long id) {
        super("Resource request not found with id: " + id);
    }
}
