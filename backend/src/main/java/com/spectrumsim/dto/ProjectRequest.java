package com.spectrumsim.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Body for creating or updating a project. The area is a rectangle from (minLat, minLng) to (maxLat, maxLng).
 */
public record ProjectRequest(

        @Schema(example = "Trivandrum 5G Rollout")
        @NotBlank @Size(max = 100)
        String name,

        @Schema(example = "Phase 1 coverage plan for the city centre")
        @Size(max = 1000)
        String description,

        @Schema(example = "8.45")
        @NotNull @DecimalMin("-90.0") @DecimalMax("90.0")
        Double minLat,

        @Schema(example = "76.88")
        @NotNull @DecimalMin("-180.0") @DecimalMax("180.0")
        Double minLng,

        @Schema(example = "8.58")
        @NotNull @DecimalMin("-90.0") @DecimalMax("90.0")
        Double maxLat,

        @Schema(example = "77.02")
        @NotNull @DecimalMin("-180.0") @DecimalMax("180.0")
        Double maxLng) {

    /**
     * Largest allowed side of the area in degrees (~220 km). Keeps the coverage grid computed later at a
     * sensible size: a whole-country project with 100 m cells would mean millions of cells.
     */
    public static final double MAX_SPAN_DEGREES = 2.0;

    @Schema(hidden = true)
    @AssertTrue(message = "bounds: minLat must be less than maxLat and minLng less than maxLng")
    public boolean isBoundsOrdered() {
        return anyNull() || (minLat < maxLat && minLng < maxLng);
    }

    @Schema(hidden = true)
    @AssertTrue(message = "bounds: the project area can be at most 2 x 2 degrees (about 220 km)")
    public boolean isAreaWithinLimit() {
        return anyNull() || (maxLat - minLat <= MAX_SPAN_DEGREES && maxLng - minLng <= MAX_SPAN_DEGREES);
    }

    /** Missing values are reported by @NotNull; the cross-field checks skip them. */
    private boolean anyNull() {
        return minLat == null || minLng == null || maxLat == null || maxLng == null;
    }
}
