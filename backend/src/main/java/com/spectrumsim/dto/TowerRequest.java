package com.spectrumsim.dto;

import com.spectrumsim.entity.TowerType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * Body for creating or updating (full replace) a tower.
 * frequencyMHz, transmitPowerDbm, rangeKm and cost are optional: when left out, the defaults of the
 * tower type are used.
 */
public record TowerRequest(

        @Schema(example = "Pattom Macro 1")
        @NotBlank @Size(max = 100)
        String name,

        @Schema(example = "8.5241")
        @NotNull @DecimalMin("-90.0") @DecimalMax("90.0")
        Double latitude,

        @Schema(example = "76.9366")
        @NotNull @DecimalMin("-180.0") @DecimalMax("180.0")
        Double longitude,

        @Schema(example = "FIVE_G_MIDBAND")
        @NotNull
        TowerType type,

        @Schema(example = "3500", description = "Optional; defaults from the tower type")
        @DecimalMin(value = "0.0", inclusive = false) @DecimalMax("100000.0")
        Double frequencyMHz,

        @Schema(example = "43", description = "Optional; defaults from the tower type")
        @DecimalMin("-30.0") @DecimalMax("80.0")
        Double transmitPowerDbm,

        @Schema(example = "2.0", description = "Optional; defaults from the tower type")
        @DecimalMin(value = "0.0", inclusive = false) @DecimalMax("50.0")
        Double rangeKm,

        @Schema(example = "3500000", description = "Optional, in INR; defaults from the tower type")
        @PositiveOrZero @Digits(integer = 12, fraction = 2)
        BigDecimal cost) {
}
