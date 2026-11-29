package com.spectrumsim.dto;

import java.time.Instant;

/** A project as returned by the API, including how many towers it has. */
public record ProjectResponse(
        Long id,
        String name,
        String description,
        double minLat,
        double minLng,
        double maxLat,
        double maxLng,
        long towerCount,
        Instant createdAt,
        Instant updatedAt) {
}
