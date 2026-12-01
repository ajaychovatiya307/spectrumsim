package com.spectrumsim.service.coverage;

import com.spectrumsim.config.CoverageProperties;
import com.spectrumsim.service.coverage.CoverageModel.Area;
import com.spectrumsim.service.coverage.CoverageModel.Cell;
import com.spectrumsim.service.coverage.CoverageModel.Result;
import com.spectrumsim.service.coverage.CoverageModel.TowerSource;
import java.util.List;
import java.util.stream.IntStream;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Grid-based coverage calculation. See docs/coverage-concepts.md, section 5.
 * <ol>
 *   <li>Split the area into square cells (each represented by its centre).</li>
 *   <li>For every cell, compute the received signal from each tower within its range and keep the strongest.</li>
 *   <li>Classify the cell as STRONG, WEAK or NONE with the configured thresholds.</li>
 * </ol>
 * Cells are independent of each other, so big grids are computed in parallel on all CPU cores. Small ones run
 * on one thread: splitting ~1 ms of work across cores costs more than it saves (measured in
 * docs/coverage-concepts.md, section 7). The engine is stateless and thread-safe.
 */
@Slf4j
@Service
public class CoverageEngine {

    /**
     * Minimum work (cells × towers) for which a parallel stream is worth it. Below it, the cost of splitting the
     * work across threads and joining the results is larger than the work itself.
     */
    static final long PARALLEL_THRESHOLD = 200_000;

    private final CoverageProperties properties;

    public CoverageEngine(CoverageProperties properties) {
        this.properties = properties;
    }

    /** Computes coverage, in parallel when the grid is big enough to benefit. */
    public Result compute(Area area, List<TowerSource> towers) {
        Grid grid = Grid.of(area, properties.cellSizeMeters(), properties.maxCells());
        return compute(area, towers, shouldRunInParallel(grid.cellCount(), towers.size()));
    }

    static boolean shouldRunInParallel(int cells, int towers) {
        return (long) cells * towers >= PARALLEL_THRESHOLD;
    }

    /**
     * @param parallel true = parallel stream; false = single thread (also used by tests and the benchmark)
     */
    public Result compute(Area area, List<TowerSource> towers, boolean parallel) {
        long start = System.nanoTime();
        Grid grid = Grid.of(area, properties.cellSizeMeters(), properties.maxCells());
        // Prepared once per tower instead of once per cell
        List<PreparedTower> prepared = towers.stream().map(tower -> PreparedTower.of(tower, area)).toList();

        IntStream indexes = IntStream.range(0, grid.cellCount());
        if (parallel) {
            indexes = indexes.parallel();
        }
        // toList() keeps the cell order even for a parallel stream
        List<Cell> cells = indexes.mapToObj(index -> computeCell(grid, index, prepared)).toList();

        int strong = 0;
        int weak = 0;
        for (Cell cell : cells) {
            if (cell.level() == CoverageLevel.STRONG) {
                strong++;
            } else if (cell.level() == CoverageLevel.WEAK) {
                weak++;
            }
        }
        long elapsedMs = (System.nanoTime() - start) / 1_000_000;
        Result result = new Result(cells, grid.rows(), grid.columns(), grid.cellSizeMeters(),
                strong, weak, cells.size() - strong - weak, elapsedMs);
        log.info("Coverage computed: {} cells ({}x{}, {} m) x {} towers in {} ms [{}] → {}% covered",
                cells.size(), grid.rows(), grid.columns(), Math.round(grid.cellSizeMeters()), towers.size(),
                elapsedMs, parallel ? "parallel" : "sequential", result.coveragePercent());
        return result;
    }

    private Cell computeCell(Grid grid, int index, List<PreparedTower> towers) {
        int row = index / grid.columns();
        int column = index % grid.columns();
        double latitude = grid.cellCenterLat(row);
        double longitude = grid.cellCenterLng(column);

        double best = Double.NEGATIVE_INFINITY;
        for (PreparedTower tower : towers) {
            // Cheap rectangle check in degrees first; only towers that may be in range get the exact distance
            if (Math.abs(latitude - tower.source().latitude()) > tower.rangeLatDegrees()
                    || Math.abs(longitude - tower.source().longitude()) > tower.rangeLngDegrees()) {
                continue;
            }
            double distanceKm = GeoUtils.haversineKm(latitude, longitude,
                    tower.source().latitude(), tower.source().longitude());
            if (distanceKm > tower.source().rangeKm()) {
                continue;
            }
            double received = SignalUtils.receivedPowerDbm(tower.source().transmitPowerDbm(),
                    tower.source().antennaGainDbi(), properties.environmentLossDb(), distanceKm,
                    tower.source().frequencyMHz());
            // A phone uses the best tower: keep the maximum, signals are not added up
            best = Math.max(best, received);
        }

        Double signal = Double.isInfinite(best) ? null : Math.round(best * 10) / 10.0;
        return new Cell(latitude, longitude, signal, classify(best));
    }

    /**
     * How many dead (NONE) cells of an existing result would become covered (WEAK or STRONG) if one more
     * tower were added. Only cells within the candidate's range are visited and compared with their current
     * best signal, so trying many candidates stays cheap: no full recalculation per candidate.
     * See docs/auto-suggest.md, section 2.
     */
    public int countNewlyCoveredCells(Result baseline, Area area, TowerSource candidate) {
        return countNewlyCoveredCells(baseline, area, candidate, new boolean[baseline.cells().size()]);
    }

    /** Like above, but cells marked in {@code excluded} (inside no-build zones) add no value when covered. */
    public int countNewlyCoveredCells(Result baseline, Area area, TowerSource candidate, boolean[] excluded) {
        PreparedTower tower = PreparedTower.of(candidate, area);
        int newlyCovered = 0;
        List<Cell> cells = baseline.cells();
        for (int i = 0; i < cells.size(); i++) {
            Cell cell = cells.get(i);
            if (excluded[i]
                    || cell.level() != CoverageLevel.NONE
                    || Math.abs(cell.latitude() - candidate.latitude()) > tower.rangeLatDegrees()
                    || Math.abs(cell.longitude() - candidate.longitude()) > tower.rangeLngDegrees()) {
                continue;
            }
            double distanceKm = GeoUtils.haversineKm(cell.latitude(), cell.longitude(),
                    candidate.latitude(), candidate.longitude());
            if (distanceKm > candidate.rangeKm()) {
                continue;
            }
            double received = SignalUtils.receivedPowerDbm(candidate.transmitPowerDbm(),
                    candidate.antennaGainDbi(), properties.environmentLossDb(), distanceKm,
                    candidate.frequencyMHz());
            // A dead cell may still have a signal below the WEAK threshold; the better of the two counts
            double best = cell.signalDbm() == null ? received : Math.max(cell.signalDbm(), received);
            if (classify(best) != CoverageLevel.NONE) {
                newlyCovered++;
            }
        }
        return newlyCovered;
    }

    /** STRONG / WEAK / NONE for a received power in dBm (minus infinity = no tower in range). */
    public CoverageLevel classify(double receivedDbm) {
        if (receivedDbm >= properties.strongThresholdDbm()) {
            return CoverageLevel.STRONG;
        }
        if (receivedDbm >= properties.weakThresholdDbm()) {
            return CoverageLevel.WEAK;
        }
        return CoverageLevel.NONE;
    }

    /** A tower plus its range expressed in degrees, for the quick pre-check. */
    private record PreparedTower(TowerSource source, double rangeLatDegrees, double rangeLngDegrees) {

        static PreparedTower of(TowerSource source, Area area) {
            // Longitude degrees are shortest at the latitude farthest from the equator: using it there makes
            // the box slightly too big (safe), never too small
            double widestLatitude = Math.max(Math.abs(area.minLat()), Math.abs(area.maxLat()));
            return new PreparedTower(source,
                    GeoUtils.kmToLatDegrees(source.rangeKm()),
                    GeoUtils.kmToLngDegrees(source.rangeKm(), widestLatitude));
        }
    }

    /**
     * Grid layout. The number of rows and columns is rounded up so the cells cover the whole area exactly;
     * the cells are therefore at most the configured size, never bigger (unless capped by maxCells).
     */
    record Grid(Area area, int rows, int columns, double cellSizeMeters) {

        static Grid of(Area area, double cellSizeMeters, int maxCells) {
            double midLat = (area.minLat() + area.maxLat()) / 2;
            double heightKm = (area.maxLat() - area.minLat()) * GeoUtils.KM_PER_DEGREE_LAT;
            double widthKm = (area.maxLng() - area.minLng()) * GeoUtils.kmPerDegreeLng(midLat);

            double cellKm = cellSizeMeters / 1000.0;
            int rows = cellsAlong(heightKm, cellKm);
            int columns = cellsAlong(widthKm, cellKm);
            if ((long) rows * columns > maxCells) {
                // Too many cells: grow the cells by the square root of the excess, then nudge until it fits
                cellKm *= Math.sqrt((double) rows * columns / maxCells);
                rows = cellsAlong(heightKm, cellKm);
                columns = cellsAlong(widthKm, cellKm);
                while ((long) rows * columns > maxCells) {
                    cellKm *= 1.01;
                    rows = cellsAlong(heightKm, cellKm);
                    columns = cellsAlong(widthKm, cellKm);
                }
            }
            return new Grid(area, rows, columns, cellKm * 1000);
        }

        private static int cellsAlong(double lengthKm, double cellKm) {
            return Math.max(1, (int) Math.ceil(lengthKm / cellKm - 1e-9));
        }

        int cellCount() {
            return rows * columns;
        }

        double cellCenterLat(int row) {
            return area.minLat() + (row + 0.5) * (area.maxLat() - area.minLat()) / rows;
        }

        double cellCenterLng(int column) {
            return area.minLng() + (column + 0.5) * (area.maxLng() - area.minLng()) / columns;
        }
    }
}
