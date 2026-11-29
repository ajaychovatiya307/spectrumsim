package com.spectrumsim.mapper;

import com.spectrumsim.dto.TowerRequest;
import com.spectrumsim.dto.TowerResponse;
import com.spectrumsim.entity.Tower;
import com.spectrumsim.entity.Tower.TowerSpec;
import com.spectrumsim.entity.TowerType;
import org.springframework.stereotype.Component;

/** Converts between tower requests, entities and responses. */
@Component
public class TowerMapper {

    public TowerResponse toResponse(Tower tower) {
        return new TowerResponse(tower.getId(), tower.getProject().getId(), tower.getName(),
                tower.getLatitude(), tower.getLongitude(), tower.getType(), tower.getFrequencyMHz(),
                tower.getTransmitPowerDbm(), tower.getRangeKm(), tower.getCost(),
                tower.getCreatedAt(), tower.getUpdatedAt());
    }

    /** Fills every optional value the client left out with the default of the tower type. */
    public TowerSpec toSpec(TowerRequest request) {
        TowerType type = request.type();
        return new TowerSpec(
                request.name().trim(),
                request.latitude(),
                request.longitude(),
                type,
                request.frequencyMHz() != null ? request.frequencyMHz() : type.defaultFrequencyMHz(),
                request.transmitPowerDbm() != null ? request.transmitPowerDbm() : type.defaultTransmitPowerDbm(),
                request.rangeKm() != null ? request.rangeKm() : type.defaultRangeKm(),
                request.cost() != null ? request.cost() : type.defaultCost());
    }
}
