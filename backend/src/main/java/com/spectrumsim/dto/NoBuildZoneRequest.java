package com.spectrumsim.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Body for creating or updating a no-build zone (a rectangle inside the project area). */
public record NoBuildZoneRequest(

        @Schema(example = "Arabian Sea")
        @NotBlank @Size(max = 100)
        String name,

        @Schema(example = "8.42")
        @NotNull @DecimalMin("-90.0") @DecimalMax("90.0")
        Double minLat,

        @Schema(example = "76.84")
        @NotNull @DecimalMin("-180.0") @DecimalMax("180.0")
        Double minLng,

        @Schema(example = "8.50")
        @NotNull @DecimalMin("-90.0") @DecimalMax("90.0")
        Double maxLat,

        @Schema(example = "76.90")
        @NotNull @DecimalMin("-180.0") @DecimalMax("180.0")
        Double maxLng) {

    @Schema(hidden = true)
    @AssertTrue(message = "bounds: minLat must be less than maxLat and minLng less than maxLng")
    public boolean isBoundsOrdered() {
        return minLat == null || minLng == null || maxLat == null || maxLng == null
                || (minLat < maxLat && minLng < maxLng);
    }
}
