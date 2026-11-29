package com.spectrumsim.dto;

import java.time.Instant;

/** A project as returned by the API. */
public record ProjectResponse(
        Long id,
        String name,
        String description,
        double minLat,
        double minLng,
        double maxLat,
        double maxLng,
        Instant createdAt,
        Instant updatedAt) {
}
