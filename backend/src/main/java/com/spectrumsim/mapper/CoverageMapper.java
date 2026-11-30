package com.spectrumsim.mapper;

import com.spectrumsim.config.CoverageProperties;
import com.spectrumsim.dto.CoverageResponse;
import com.spectrumsim.dto.CoverageResponse.CellResponse;
import com.spectrumsim.dto.CoverageResponse.Summary;
import com.spectrumsim.service.coverage.CoverageModel.Result;
import java.math.BigDecimal;
import java.time.Instant;
import org.springframework.stereotype.Component;

/** Converts a coverage engine result into the API response. */
@Component
public class CoverageMapper {

    private final CoverageProperties coverageProperties;

    public CoverageMapper(CoverageProperties coverageProperties) {
        this.coverageProperties = coverageProperties;
    }

    public CoverageResponse toResponse(Long projectId, Result result, int towerCount, BigDecimal totalCost,
                                       Instant calculatedAt) {
        Summary summary = new Summary(towerCount, totalCost, result.totalCells(), result.strongCells(),
                result.weakCells(), result.deadZoneCells(), result.coveragePercent(),
                result.strongCoveragePercent(), result.rows(), result.columns(),
                Math.round(result.cellSizeMeters() * 10) / 10.0, result.calculationTimeMs(), calculatedAt,
                coverageProperties.strongThresholdDbm(), coverageProperties.weakThresholdDbm());
        return new CoverageResponse(projectId, summary, result.cells().stream()
                .map(cell -> new CellResponse(round6(cell.latitude()), round6(cell.longitude()), cell.signalDbm(),
                        cell.level()))
                .toList());
    }

    /**
     * 6 decimal places ≈ 0.1 m, far finer than a grid cell. Full double precision (8.420909090909091) would
     * only make the response bigger: a 12 000-cell grid shrinks by about a sixth (1.13 MB → 0.94 MB).
     */
    static double round6(double value) {
        return Math.round(value * 1e6) / 1e6;
    }
}
