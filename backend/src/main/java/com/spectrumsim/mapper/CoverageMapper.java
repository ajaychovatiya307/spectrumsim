package com.spectrumsim.mapper;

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

    public CoverageResponse toResponse(Long projectId, Result result, int towerCount, BigDecimal totalCost,
                                       Instant calculatedAt) {
        Summary summary = new Summary(towerCount, totalCost, result.totalCells(), result.strongCells(),
                result.weakCells(), result.deadZoneCells(), result.coveragePercent(),
                result.strongCoveragePercent(), result.rows(), result.columns(),
                Math.round(result.cellSizeMeters() * 10) / 10.0, result.calculationTimeMs(), calculatedAt);
        return new CoverageResponse(projectId, summary, result.cells().stream()
                .map(cell -> new CellResponse(cell.latitude(), cell.longitude(), cell.signalDbm(), cell.level()))
                .toList());
    }

}
