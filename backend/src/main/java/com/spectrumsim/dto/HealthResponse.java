package com.spectrumsim.dto;

import java.time.Instant;

/**
 * Response of {@code GET /api/v1/health}.
 *
 * @param status    "UP" when the API is running
 * @param service   application name
 * @param timestamp server time of the response (UTC)
 */
public record HealthResponse(String status, String service, Instant timestamp) {
}
