package com.spectrumsim.controller;

import com.spectrumsim.dto.HealthResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Lightweight "is the API alive?" endpoint for the frontend status indicator.
 * Detailed checks (database, disk, ...) live in Actuator at {@code /actuator/health}.
 */
@RestController
@RequestMapping("/api/v1/health")
@Tag(name = "Health", description = "API availability")
public class HealthController {

    private final String serviceName;

    public HealthController(@Value("${spring.application.name}") String serviceName) {
        this.serviceName = serviceName;
    }

    @GetMapping
    @Operation(summary = "Check that the API is running")
    public HealthResponse health() {
        return new HealthResponse("UP", serviceName, Instant.now());
    }
}
