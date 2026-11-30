package com.spectrumsim.dto;

import com.spectrumsim.entity.TowerType;
import com.spectrumsim.service.coverage.CoverageLevel;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Coverage of one project: a summary plus every grid cell.
 * Cells are ordered row by row from the south-west corner (row 0 = south, column 0 = west).
 */
public record CoverageResponse(Long projectId, Summary summary, List<CellResponse> cells) {

    /**
     * @param towerCount            towers in the project
     * @param towersByType          towers per type; every type is listed, also with 0
     * @param totalCost             sum of all tower costs, INR
     * @param totalCells            cells in the grid (rows × columns)
     * @param strongCells           cells with STRONG signal
     * @param weakCells             cells with WEAK signal
     * @param deadZoneCells         cells without usable signal
     * @param coveragePercent       STRONG + WEAK share, 0-100
     * @param strongCoveragePercent STRONG share, 0-100
     * @param rows                  grid rows
     * @param columns               grid columns
     * @param cellSizeMeters        cell size actually used
     * @param calculationTimeMs     how long the calculation took
     * @param calculatedAt          when it was calculated (older than "now" when served from the cache)
     * @param strongThresholdDbm    received power at or above this counts as STRONG (for legends)
     * @param weakThresholdDbm      received power at or above this counts as WEAK; below is NONE
     */
    public record Summary(int towerCount, Map<TowerType, Integer> towersByType, BigDecimal totalCost, int totalCells, int strongCells, int weakCells,
                          int deadZoneCells, double coveragePercent, double strongCoveragePercent, int rows,
                          int columns, double cellSizeMeters, long calculationTimeMs, Instant calculatedAt,
                          double strongThresholdDbm, double weakThresholdDbm) {
    }

    /**
     * @param signalDbm strongest received power, or null when no tower reaches the cell
     */
    public record CellResponse(double latitude, double longitude, Double signalDbm, CoverageLevel level) {
    }
}
