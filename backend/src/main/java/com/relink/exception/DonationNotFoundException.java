package com.relink.exception;

/**
 * Thrown when a requested donation cannot be found by its identifier.
 */
public class DonationNotFoundException extends RuntimeException {

    public DonationNotFoundException(Long id) {
        super("Donation not found with id: " + id);
    }
}
