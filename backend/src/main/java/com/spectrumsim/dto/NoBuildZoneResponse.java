package com.spectrumsim.dto;

import com.spectrumsim.entity.NoBuildZone;
import java.time.Instant;

/** A no-build zone as returned by the API. */
public record NoBuildZoneResponse(Long id, Long projectId, String name, double minLat, double minLng,
                                  double maxLat, double maxLng, Instant createdAt, Instant updatedAt) {

    public static NoBuildZoneResponse from(NoBuildZone zone) {
        return new NoBuildZoneResponse(zone.getId(), zone.getProject().getId(), zone.getName(), zone.getMinLat(),
                zone.getMinLng(), zone.getMaxLat(), zone.getMaxLng(), zone.getCreatedAt(), zone.getUpdatedAt());
    }
}
