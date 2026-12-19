package com.relink.model;

/**
 * Lifecycle status of an NGO resource request.
 */
public enum RequestStatus {
    OPEN,
    MATCHED,
    PARTIALLY_FULFILLED,
    FULFILLED,
    CANCELLED
}
