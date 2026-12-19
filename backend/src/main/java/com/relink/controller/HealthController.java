package com.relink.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Health check REST controller for verifying that the ReLink API is running.
 */
@RestController
@RequestMapping("/api")
public class HealthController {

    /**
     * Returns the current service status and welcome message.
     *
     * @return HTTP 200 with project name, status, and welcome message
     */
    @GetMapping("/health")
    public ResponseEntity<HealthResponse> getHealth() {
        HealthResponse response = new HealthResponse(
                "ReLink",
                "Running",
                "Welcome to ReLink API!"
        );
        return ResponseEntity.ok(response);
    }

    /**
     * Immutable response payload for the health-check endpoint.
     */
    public record HealthResponse(String project, String status, String message) {
    }
}
