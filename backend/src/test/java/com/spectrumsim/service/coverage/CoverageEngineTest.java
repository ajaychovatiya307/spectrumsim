package com.spectrumsim.service.coverage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import com.spectrumsim.config.CoverageProperties;
import com.spectrumsim.entity.TowerType;
import com.spectrumsim.service.coverage.CoverageModel.Area;
import com.spectrumsim.service.coverage.CoverageModel.Cell;
import com.spectrumsim.service.coverage.CoverageModel.Result;
import com.spectrumsim.service.coverage.CoverageModel.TowerSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Unit tests: no Spring, no database. Default settings: 200 m cells, −85 / −100 dBm thresholds, 40 dB loss. */
class CoverageEngineTest {

    private static final CoverageProperties DEFAULTS = new CoverageProperties(200, 40_000, 40, -85, -100);
    private static final double ENVIRONMENT_LOSS = 40;

    /** ~6.7 km × 6.6 km test area in Trivandrum, centred on (8.50, 76.95). */
    private static final Area AREA = new Area(8.47, 76.92, 8.53, 76.98);
    private static final double CENTER_LAT = 8.50;
    private static final double CENTER_LNG = 76.95;

    private final CoverageEngine engine = new CoverageEngine(DEFAULTS);

    private static TowerSource tower(TowerType type, double lat, double lng) {
        return new TowerSource(lat, lng, type.defaultTransmitPowerDbm(), type.antennaGainDbi(),
                type.defaultFrequencyMHz(), type.defaultRangeKm());
    }

    private static Cell nearestCell(Result result, double lat, double lng) {
        return result.cells().stream()
                .min(Comparator.comparingDouble(c -> GeoUtils.haversineKm(c.latitude(), c.longitude(), lat, lng)))
                .orElseThrow();
    }

    private static double distanceKm(Cell cell, TowerSource tower) {
        return GeoUtils.haversineKm(cell.latitude(), cell.longitude(), tower.latitude(), tower.longitude());
    }

    @Nested
    class Grid {

        @Test
        void splitsTheAreaIntoCellsOfAtMostTheConfiguredSize() {
            Result result = engine.compute(AREA, List.of());

            // 6.67 km high / 0.2 km → 34 rows; 6.59 km wide / 0.2 km → 33 columns (rounded up)
            assertThat(result.rows()).isEqualTo(34);
            assertThat(result.columns()).isEqualTo(33);
            assertThat(result.totalCells()).isEqualTo(34 * 33);
            assertThat(result.cellSizeMeters()).isEqualTo(200);
        }

        @Test
        void cellCentresStayInsideTheAreaIncludingTheEdges() {
            Result result = engine.compute(AREA, List.of());

            assertThat(result.cells()).allSatisfy(cell -> {
                assertThat(cell.latitude()).isBetween(AREA.minLat(), AREA.maxLat());
                assertThat(cell.longitude()).isBetween(AREA.minLng(), AREA.maxLng());
            });
            // First cell sits half a cell from the south-west corner, last cell half a cell from the north-east
            Cell first = result.cells().getFirst();
            Cell last = result.cells().getLast();
            double halfLatStep = (AREA.maxLat() - AREA.minLat()) / result.rows() / 2;
            assertThat(first.latitude()).isCloseTo(AREA.minLat() + halfLatStep, within(1e-12));
            assertThat(last.latitude()).isCloseTo(AREA.maxLat() - halfLatStep, within(1e-12));
        }

        @Test
        void hugeAreasGetBiggerCellsToStayUnderTheLimit() {
            CoverageEngine capped = new CoverageEngine(new CoverageProperties(200, 1_000, 40, -85, -100));

            Result result = capped.compute(new Area(8.0, 76.0, 10.0, 78.0), List.of());

            assertThat(result.totalCells()).isLessThanOrEqualTo(1_000);
            assertThat(result.totalCells()).isGreaterThan(900); // the cap is used well, not wasted
            assertThat(result.cellSizeMeters()).isGreaterThan(200);
        }

        @Test
        void largestAllowedProjectWithMostTowersStaysWithinTheCellLimit() {
            // The API allows at most 2° × 2° (ProjectRequest) and 500 towers (TowerService).
            // Uncapped, 200 m cells would give ~1.2 million cells × 500 towers ≈ 615 million calculations.
            Area largest = new Area(8.0, 76.0, 10.0, 78.0);
            List<TowerSource> towers = new ArrayList<>();
            for (int i = 0; i < 500; i++) {
                towers.add(tower(TowerType.values()[i % 3], 8.0 + (i % 25) * 0.08, 76.0 + (i / 25) * 0.1));
            }

            Result result = engine.compute(largest, towers);

            assertThat(result.totalCells()).isLessThanOrEqualTo(DEFAULTS.maxCells());
            assertThat((long) result.totalCells() * towers.size()).isLessThanOrEqualTo(20_000_000L);
            assertThat(result.cellSizeMeters()).isGreaterThan(1_000); // cells grew from 200 m to ~1.1 km
            assertThat(result.strongCells() + result.weakCells() + result.deadZoneCells())
                    .isEqualTo(result.totalCells());
        }

        @Test
        void tinyAreasHaveAtLeastOneCell() {
            Result result = engine.compute(new Area(8.5, 76.9, 8.5001, 76.9001), List.of());

            assertThat(result.totalCells()).isEqualTo(1);
        }
    }

    @Nested
    class NoTowers {

        @Test
        void everythingIsADeadZone() {
            Result result = engine.compute(AREA, List.of());

            assertThat(result.cells()).allSatisfy(cell -> {
                assertThat(cell.level()).isEqualTo(CoverageLevel.NONE);
                assertThat(cell.signalDbm()).isNull();
            });
            assertThat(result.coveragePercent()).isZero();
            assertThat(result.deadZoneCells()).isEqualTo(result.totalCells());
            assertThat(result.strongCells()).isZero();
            assertThat(result.weakCells()).isZero();
        }
    }

    @Nested
    class OneTower {

        private final TowerSource midBand = tower(TowerType.FIVE_G_MIDBAND, CENTER_LAT, CENTER_LNG);
        private final Result result = engine.compute(AREA, List.of(midBand));

        @Test
        void cellNextToTheMastIsStrongWithTheExpectedSignal() {
            Cell cell = nearestCell(result, CENTER_LAT, CENTER_LNG);
            double expected = SignalUtils.receivedPowerDbm(43, 17, ENVIRONMENT_LOSS, distanceKm(cell, midBand), 3500);

            assertThat(cell.level()).isEqualTo(CoverageLevel.STRONG);
            assertThat(cell.signalDbm()).isCloseTo(expected, within(0.05));
        }

        @Test
        void signalGetsWeakerWithDistance() {
            List<Cell> covered = result.cells().stream().filter(c -> c.signalDbm() != null)
                    .sorted(Comparator.comparingDouble(c -> distanceKm(c, midBand))).toList();

            for (int i = 1; i < covered.size(); i++) {
                assertThat(covered.get(i).signalDbm()).isLessThanOrEqualTo(covered.get(i - 1).signalDbm());
            }
        }

        @Test
        void levelsFollowDistanceStrongNearWeakAtTheEdgeNoneBeyondRange() {
            assertThat(result.cells()).allSatisfy(cell -> {
                double d = distanceKm(cell, midBand);
                if (d <= 1.0) {
                    assertThat(cell.level()).as("%.2f km", d).isEqualTo(CoverageLevel.STRONG);
                } else if (d >= 1.3 && d <= 2.0) {
                    assertThat(cell.level()).as("%.2f km", d).isEqualTo(CoverageLevel.WEAK);
                } else if (d > 2.0) {
                    assertThat(cell.level()).as("%.2f km", d).isEqualTo(CoverageLevel.NONE);
                }
            });
        }

        @Test
        void coveredShareMatchesTheCircleOfTheTowerRange() {
            // A 2 km circle covers π·2² ≈ 12.57 km² of the ~43.9 km² area ≈ 28.6 %
            double areaKm2 = (AREA.maxLat() - AREA.minLat()) * GeoUtils.KM_PER_DEGREE_LAT
                    * (AREA.maxLng() - AREA.minLng()) * GeoUtils.kmPerDegreeLng(CENTER_LAT);
            double expectedPercent = Math.PI * 2 * 2 / areaKm2 * 100;

            assertThat(result.coveragePercent()).isCloseTo(expectedPercent, within(1.5));
            assertThat(result.strongCells() + result.weakCells() + result.deadZoneCells())
                    .isEqualTo(result.totalCells());
        }
    }

    @Nested
    class OverlappingTowers {

        @Test
        void eachCellKeepsTheStrongestSignalSignalsAreNotAdded() {
            TowerSource west = tower(TowerType.FIVE_G_MIDBAND, CENTER_LAT, 76.94);
            TowerSource east = tower(TowerType.FIVE_G_MIDBAND, CENTER_LAT, 76.96);

            Result both = engine.compute(AREA, List.of(west, east));
            Result westOnly = engine.compute(AREA, List.of(west));
            Result eastOnly = engine.compute(AREA, List.of(east));

            for (int i = 0; i < both.totalCells(); i++) {
                Double a = westOnly.cells().get(i).signalDbm();
                Double b = eastOnly.cells().get(i).signalDbm();
                // Plain ifs: a "?:" mixing Double and Math.max(double) would unbox a null and throw
                Double expected;
                if (a == null) {
                    expected = b;
                } else if (b == null) {
                    expected = a;
                } else {
                    expected = Math.max(a, b);
                }
                assertThat(both.cells().get(i).signalDbm()).isEqualTo(expected);
            }
        }

        @Test
        void addingATowerNeverMakesCoverageWorse() {
            TowerSource first = tower(TowerType.FOUR_G_LTE, 8.49, 76.94);
            TowerSource second = tower(TowerType.FIVE_G_MMWAVE, 8.51, 76.96);

            Result one = engine.compute(AREA, List.of(first));
            Result two = engine.compute(AREA, List.of(first, second));

            assertThat(two.coveragePercent()).isGreaterThanOrEqualTo(one.coveragePercent());
            assertThat(two.deadZoneCells()).isLessThanOrEqualTo(one.deadZoneCells());
            for (int i = 0; i < one.totalCells(); i++) {
                Double before = one.cells().get(i).signalDbm();
                Double after = two.cells().get(i).signalDbm();
                if (before != null) {
                    assertThat(after).isGreaterThanOrEqualTo(before);
                }
            }
        }

        @Test
        void aStrongerTowerWinsWhereBothReach() {
            TowerSource lte = tower(TowerType.FOUR_G_LTE, CENTER_LAT, CENTER_LNG);
            TowerSource mmWave = tower(TowerType.FIVE_G_MMWAVE, CENTER_LAT, CENTER_LNG);

            Cell cell = nearestCell(engine.compute(AREA, List.of(lte, mmWave)), 8.505, CENTER_LNG);

            // At ~0.55 km the LTE macro cell is far stronger than the mmWave small cell (out of its 0.5 km range)
            double lteOnly = SignalUtils.receivedPowerDbm(46, 17, ENVIRONMENT_LOSS, distanceKm(cell, lte), 1800);
            assertThat(cell.signalDbm()).isCloseTo(lteOnly, within(0.05));
        }
    }

    @Nested
    class EdgesAndLimits {

        @Test
        void towerInTheCornerCoversTheCornerCellsOnly() {
            TowerSource corner = tower(TowerType.FIVE_G_MIDBAND, AREA.minLat(), AREA.minLng());

            Result result = engine.compute(AREA, List.of(corner));

            assertThat(result.cells().getFirst().level()).isEqualTo(CoverageLevel.STRONG);
            assertThat(result.cells().getLast().level()).isEqualTo(CoverageLevel.NONE);
            // A quarter circle of 2 km → roughly a quarter of the single-tower coverage
            assertThat(result.coveragePercent()).isBetween(5.0, 9.0);
        }

        @Test
        void towerJustOutsideTheAreaStillCoversNearbyCells() {
            // Towers are kept inside projects by the API, but the engine itself must handle any position
            TowerSource outside = tower(TowerType.FOUR_G_LTE, AREA.minLat() - 0.01, CENTER_LNG);

            Result result = engine.compute(AREA, List.of(outside));

            assertThat(result.coveragePercent()).isGreaterThan(0);
        }

        @Test
        void rangeIsAHardCutOffEvenForPowerfulTowers() {
            // 80 dBm would reach far, but the planner limited the range to 0.3 km
            TowerSource limited = new TowerSource(CENTER_LAT, CENTER_LNG, 80, 17, 1800, 0.3);

            Result result = engine.compute(AREA, List.of(limited));

            assertThat(result.cells()).allSatisfy(cell -> {
                if (distanceKm(cell, limited) > 0.3) {
                    assertThat(cell.level()).isEqualTo(CoverageLevel.NONE);
                }
            });
            assertThat(result.strongCells()).isPositive();
        }
    }

    @Nested
    class ParallelAndClassification {

        @Test
        void parallelAndSequentialGiveIdenticalResults() {
            List<TowerSource> towers = List.of(
                    tower(TowerType.FOUR_G_LTE, 8.48, 76.93),
                    tower(TowerType.FIVE_G_MIDBAND, 8.51, 76.96),
                    tower(TowerType.FIVE_G_MMWAVE, 8.50, 76.95));

            Result parallel = engine.compute(AREA, towers, true);
            Result sequential = engine.compute(AREA, towers, false);

            assertThat(parallel.cells()).isEqualTo(sequential.cells());
            assertThat(parallel.coveragePercent()).isEqualTo(sequential.coveragePercent());
        }

        @Test
        void runsInParallelOnlyWhenThereIsEnoughWork() {
            // Default project: 12 320 cells x 8 towers ≈ 98 600 calculations → one thread is faster
            assertThat(CoverageEngine.shouldRunInParallel(12_320, 8)).isFalse();
            // Fine grid: 195 800 cells x 40 towers ≈ 7.8 million → parallel
            assertThat(CoverageEngine.shouldRunInParallel(195_800, 40)).isTrue();
            assertThat(CoverageEngine.shouldRunInParallel(200_000, 1)).isTrue();
            assertThat(CoverageEngine.shouldRunInParallel(10_000, 0)).isFalse();
        }

        @Test
        void automaticModeGivesTheSameResultAsBothExplicitModes() {
            List<TowerSource> towers = List.of(tower(TowerType.FOUR_G_LTE, 8.49, 76.94));

            assertThat(engine.compute(AREA, towers).cells()).isEqualTo(engine.compute(AREA, towers, true).cells());
        }

        @Test
        void thresholdsAreInclusive() {
            assertThat(engine.classify(-60)).isEqualTo(CoverageLevel.STRONG);
            assertThat(engine.classify(-85)).isEqualTo(CoverageLevel.STRONG);
            assertThat(engine.classify(-85.01)).isEqualTo(CoverageLevel.WEAK);
            assertThat(engine.classify(-100)).isEqualTo(CoverageLevel.WEAK);
            assertThat(engine.classify(-100.01)).isEqualTo(CoverageLevel.NONE);
            assertThat(engine.classify(Double.NEGATIVE_INFINITY)).isEqualTo(CoverageLevel.NONE);
        }

        @Test
        void percentagesAreRoundedToOneDecimal() {
            Result result = new Result(List.of(
                    new Cell(0, 0, -80.0, CoverageLevel.STRONG),
                    new Cell(0, 0, -90.0, CoverageLevel.WEAK),
                    new Cell(0, 0, null, CoverageLevel.NONE)), 1, 3, 200, 1, 1, 1, 0);

            assertThat(result.coveragePercent()).isEqualTo(66.7);
            assertThat(result.strongCoveragePercent()).isEqualTo(33.3);
        }

        @Test
        void inconsistentSettingsAreRejected() {
            assertThatThrownBy(() -> new CoverageProperties(200, 40_000, 40, -100, -85))
                    .isInstanceOf(IllegalStateException.class).hasMessageContaining("strong-threshold");
            assertThatThrownBy(() -> new CoverageProperties(5, 40_000, 40, -85, -100))
                    .isInstanceOf(IllegalStateException.class);
            assertThatThrownBy(() -> new CoverageProperties(200, 0, 40, -85, -100))
                    .isInstanceOf(IllegalStateException.class);
            // A typo like 40000000 must not silently remove the protection
            assertThatThrownBy(() -> new CoverageProperties(200, 40_000_000, 40, -85, -100))
                    .isInstanceOf(IllegalStateException.class).hasMessageContaining("between 1 and 1000000");
            assertThatThrownBy(() -> new CoverageProperties(200, 40_000, -1, -85, -100))
                    .isInstanceOf(IllegalStateException.class);
        }
    }
}
