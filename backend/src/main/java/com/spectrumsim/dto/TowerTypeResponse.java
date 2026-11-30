package com.spectrumsim.dto;

import com.spectrumsim.entity.TowerType;
import java.math.BigDecimal;

/** A tower type with its display label and default values, for building "add tower" forms. */
public record TowerTypeResponse(TowerType type, String label, double frequencyMHz, double transmitPowerDbm,
                                double rangeKm, BigDecimal cost, double antennaGainDbi) {

    public static TowerTypeResponse from(TowerType type) {
        return new TowerTypeResponse(type, type.label(), type.defaultFrequencyMHz(),
                type.defaultTransmitPowerDbm(), type.defaultRangeKm(), type.defaultCost(), type.antennaGainDbi());
    }
}
