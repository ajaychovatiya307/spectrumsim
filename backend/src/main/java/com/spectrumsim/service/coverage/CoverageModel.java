package com.spectrumsim.service.coverage;

import com.spectrumsim.entity.NoBuildZone;
import com.spectrumsim.entity.Project;
import com.spectrumsim.entity.Tower;
import java.util.List;

/** Input and output types of the {@link CoverageEngine}. Plain records, so the engine is easy to test. */
public final class CoverageModel {

    private CoverageModel() {
    }

    /** A rectangle: the area to analyse, or a no-build zone inside it. */
    public record Area(double minLat, double minLng, double maxLat, double maxLng) {

        public static Area of(Project project) {
            return new Area(project.getMinLat(), project.getMinLng(), project.getMaxLat(), project.getMaxLng());
        }

        public static Area of(NoBuildZone zone) {
            return new Area(zone.getMinLat(), zone.getMinLng(), zone.getMaxLat(), zone.getMaxLng());
        }

        /** True when the point lies inside the rectangle, edges included. */
        public boolean contains(double latitude, double longitude) {
            return latitude >= minLat && latitude <= maxLat && longitude >= minLng && longitude <= maxLng;
        }
    }

    /**
     * Marks the cells whose centre lies inside any of the given no-build zones. Such cells do not need a tower
     * nearby (nobody plans coverage for the sea), so the suggestion ignores them: they are not dead zones and
     * covering them adds no value. Index = cell index in {@code result.cells()}.
     */
    public static boolean[] excludedCells(Result result, List<Area> noBuildZones) {
        boolean[] excluded = new boolean[result.cells().size()];
        if (noBuildZones.isEmpty()) {
            return excluded;
        }
        for (int i = 0; i < excluded.length; i++) {
            Cell cell = result.cells().get(i);
            for (Area zone : noBuildZones) {
                if (zone.contains(cell.latitude(), cell.longitude())) {
                    excluded[i] = true;
                    break;
                }
            }
        }
        return excluded;
    }

    /** What the engine needs to know about a tower to compute its signal. */
    public record TowerSource(double latitude, double longitude, double transmitPowerDbm, double antennaGainDbi,
                              double frequencyMHz, double rangeKm) {

        public static TowerSource of(Tower tower) {
            return new TowerSource(tower.getLatitude(), tower.getLongitude(), tower.getTransmitPowerDbm(),
                    tower.getType().antennaGainDbi(), tower.getFrequencyMHz(), tower.getRangeKm());
        }
    }

    /**
     * One grid cell, represented by its centre point.
     *
     * @param signalDbm strongest received power, rounded to 0.1 dB; null when no tower reaches the cell
     */
    public record Cell(double latitude, double longitude, Double signalDbm, CoverageLevel level) {
    }

    /**
     * Result of one coverage calculation.
     *
     * @param cells              all cells, row by row from south-west to north-east
     * @param rows               number of grid rows (south → north)
     * @param columns            number of grid columns (west → east)
     * @param cellSizeMeters     cell size actually used (may be bigger than configured for large areas)
     * @param strongCells        cells with STRONG signal
     * @param weakCells          cells with WEAK signal
     * @param deadZoneCells      cells with no usable signal (NONE)
     * @param calculationTimeMs  how long the calculation took
     */
    public record Result(List<Cell> cells, int rows, int columns, double cellSizeMeters,
                         int strongCells, int weakCells, int deadZoneCells, long calculationTimeMs) {

        public int totalCells() {
            return cells.size();
        }

        /** Share of cells with at least WEAK signal, in percent (0-100, one decimal). */
        public double coveragePercent() {
            return percentOf(strongCells + weakCells);
        }

        /** Share of cells with STRONG signal, in percent (0-100, one decimal). */
        public double strongCoveragePercent() {
            return percentOf(strongCells);
        }

        private double percentOf(int count) {
            return cells.isEmpty() ? 0 : Math.round(count * 1000.0 / cells.size()) / 10.0;
        }
    }
}
