package com.spectrumsim.dto;

import java.math.BigDecimal;

/**
 * A proposed next tower. Nothing is created: the client can accept it by posting {@code tower} to the tower API.
 *
 * @param found                 false when there is nothing to improve (see {@code message})
 * @param message               short explanation for the user
 * @param tower                 the proposed tower with its type's default values, or null
 * @param coverageBeforePercent coverage now, 0-100
 * @param coverageAfterPercent  coverage with the proposed tower, 0-100
 * @param coverageGainPercent   after − before, in percentage points
 * @param addedCost             cost of the proposed tower, INR
 * @param deadZone              the dead zone the proposal targets, or null if there is none
 * @param candidatesEvaluated   how many position × type combinations were compared
 * @param calculationTimeMs     how long the search took
 */
public record SuggestionResponse(boolean found, String message, TowerRequest tower, double coverageBeforePercent,
                                 double coverageAfterPercent, double coverageGainPercent, BigDecimal addedCost,
                                 DeadZoneResponse deadZone, int candidatesEvaluated, long calculationTimeMs) {

    /** The largest dead zone at the time of the request. */
    public record DeadZoneResponse(int cellCount, double areaKm2, double centerLatitude, double centerLongitude) {
    }
}
