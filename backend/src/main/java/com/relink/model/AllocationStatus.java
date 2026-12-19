package com.relink.model;

/**
 * Lifecycle statuses for a donation-to-request allocation.
 */
public enum AllocationStatus {
    PENDING,
    ACCEPTED,
    REJECTED,
    PICKUP_SCHEDULED,
    IN_TRANSIT,
    DELIVERED,
    CANCELLED
}
