package com.spectrumsim.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Coverage model settings from {@code app.coverage.*}. See docs/coverage-concepts.md.
 *
 * @param cellSizeMeters      side of one grid cell
 * @param maxCells            upper limit for the number of cells; bigger areas get bigger cells
 * @param environmentLossDb   extra loss on top of Free Space Path Loss (walls, trees, cables)
 * @param strongThresholdDbm  received power at or above this is STRONG
 * @param weakThresholdDbm    received power at or above this (and below strong) is WEAK; below is NONE
 */
@ConfigurationProperties(prefix = "app.coverage")
public record CoverageProperties(double cellSizeMeters, int maxCells, double environmentLossDb,
                                 double strongThresholdDbm, double weakThresholdDbm) {

    public CoverageProperties {
        if (cellSizeMeters < 10) {
            throw new IllegalStateException("app.coverage.cell-size-meters must be at least 10");
        }
        if (maxCells < 1) {
            throw new IllegalStateException("app.coverage.max-cells must be at least 1");
        }
        if (environmentLossDb < 0) {
            throw new IllegalStateException("app.coverage.environment-loss-db must not be negative");
        }
        if (strongThresholdDbm <= weakThresholdDbm) {
            throw new IllegalStateException(
                    "app.coverage.strong-threshold-dbm must be greater than weak-threshold-dbm");
        }
    }
}
