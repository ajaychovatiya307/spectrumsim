package com.spectrumsim.dto;

import com.spectrumsim.entity.TowerType;
import java.math.BigDecimal;
import java.time.Instant;

/** A tower as returned by the API. */
public record TowerResponse(
        Long id,
        Long projectId,
        String name,
        double latitude,
        double longitude,
        TowerType type,
        double frequencyMHz,
        double transmitPowerDbm,
        double rangeKm,
        BigDecimal cost,
        Instant createdAt,
        Instant updatedAt) {
}
