package com.spectrumsim.service.coverage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.spectrumsim.service.coverage.CoverageModel.Area;
import com.spectrumsim.service.coverage.CoverageModel.Cell;
import com.spectrumsim.service.coverage.CoverageModel.Result;
import com.spectrumsim.service.coverage.DeadZoneDetector.DeadZone;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/**
 * Grids are written as text: '#' = dead (NONE), '.' = covered. Row r, column c has its centre at
 * latitude 8.0 + r × 0.01 and longitude 76.0 + c × 0.01, so positions are easy to read back.
 */
class DeadZoneDetectorTest {

    private static final double STEP = 0.01;

    private final DeadZoneDetector detector = new DeadZoneDetector();

    /** Builds a coverage result from a text grid. */
    private static Result grid(String... rows) {
        List<Cell> cells = new ArrayList<>();
        int dead = 0;
        for (int r = 0; r < rows.length; r++) {
            for (int c = 0; c < rows[r].length(); c++) {
                boolean isDead = rows[r].charAt(c) == '#';
                dead += isDead ? 1 : 0;
                cells.add(new Cell(8.0 + r * STEP, 76.0 + c * STEP, isDead ? null : -80.0,
                        isDead ? CoverageLevel.NONE : CoverageLevel.STRONG));
            }
        }
        return new Result(cells, rows.length, rows[0].length(), 1000, cells.size() - dead, 0, dead, 0);
    }

    /** Area whose cells are each exactly the grid step in size (centres sit half a step inside). */
    private static Area areaOf(int rows, int columns) {
        return new Area(8.0 - STEP / 2, 76.0 - STEP / 2, 8.0 + (rows - 0.5) * STEP, 76.0 + (columns - 0.5) * STEP);
    }

    private static int rowOf(double latitude) {
        return (int) Math.round((latitude - 8.0) / STEP);
    }

    private static int columnOf(double longitude) {
        return (int) Math.round((longitude - 76.0) / STEP);
    }

    @Test
    void findsTheZonesOfTheDocumentationExample() {
        Result result = grid(
                "##....",
                "##..#.",
                "....##",
                ".#..##",
                "......",
                "#.....");

        List<DeadZone> zones = detector.findAll(result, areaOf(6, 6));

        assertThat(zones).extracting(DeadZone::cellCount).containsExactly(5, 4, 1, 1);
        DeadZone largest = zones.getFirst();
        // Zone B: (1,4) (2,4) (2,5) (3,4) (3,5); centroid (2.2, 4.4) → nearest cell (2,4)
        assertThat(rowOf(largest.centerLatitude())).isEqualTo(2);
        assertThat(columnOf(largest.centerLongitude())).isEqualTo(4);
        assertThat(largest.cells()).extracting(c -> rowOf(c.latitude()) + "," + columnOf(c.longitude()))
                .containsExactly("1,4", "2,4", "3,4", "2,5", "3,5"); // BFS order, as traced in the doc
        assertThat(rowOf(largest.minLat())).isEqualTo(1);
        assertThat(rowOf(largest.maxLat())).isEqualTo(3);
        assertThat(columnOf(largest.minLng())).isEqualTo(4);
        assertThat(columnOf(largest.maxLng())).isEqualTo(5);
    }

    @Test
    void fullyCoveredGridHasNoDeadZone() {
        Result result = grid("...", "...", "...");

        assertThat(detector.findLargest(result, areaOf(3, 3))).isEmpty();
        assertThat(detector.findAll(result, areaOf(3, 3))).isEmpty();
    }

    @Test
    void fullyDeadGridIsOneZoneCentredInTheMiddle() {
        Result result = grid("#####", "#####", "#####", "#####", "#####");

        DeadZone zone = detector.findLargest(result, areaOf(5, 5)).orElseThrow();

        assertThat(zone.cellCount()).isEqualTo(25);
        assertThat(rowOf(zone.centerLatitude())).isEqualTo(2);
        assertThat(columnOf(zone.centerLongitude())).isEqualTo(2);
    }

    @Test
    void cellsTouchingOnlyAtACornerAreSeparateZones() {
        Result result = grid(
                "#.",
                ".#");

        assertThat(detector.findAll(result, areaOf(2, 2))).extracting(DeadZone::cellCount).containsExactly(1, 1);
    }

    @Test
    void centreOfACShapedZoneIsInsideTheZoneNotInTheCoveredMiddle() {
        Result result = grid(
                "#####",
                "#....",
                "#....",
                "#....",
                "#####");

        DeadZone zone = detector.findLargest(result, areaOf(5, 5)).orElseThrow();

        // The plain centroid (row 2, column ~1.4) lies in the covered part; the chosen centre must be dead
        assertThat(zone.cellCount()).isEqualTo(13);
        int row = rowOf(zone.centerLatitude());
        int column = columnOf(zone.centerLongitude());
        assertThat(result.cells().get(row * 5 + column).level()).isEqualTo(CoverageLevel.NONE);
        assertThat(column).isZero(); // the left bar of the C
    }

    @Test
    void equalSizedZonesKeepTheirDiscoveryOrder() {
        Result result = grid(
                "##.##",
                ".....");

        Optional<DeadZone> largest = detector.findLargest(result, areaOf(2, 5));

        assertThat(largest).isPresent();
        assertThat(columnOf(largest.get().centerLongitude())).isLessThanOrEqualTo(1); // the left zone
    }

    @Test
    void areaIsCellCountTimesCellArea() {
        Result result = grid("##", "#.");
        Area area = areaOf(2, 2);
        double cellAreaKm2 = (STEP * GeoUtils.KM_PER_DEGREE_LAT)
                * (STEP * GeoUtils.kmPerDegreeLng((area.minLat() + area.maxLat()) / 2));

        DeadZone zone = detector.findLargest(result, area).orElseThrow();

        assertThat(zone.areaKm2()).isCloseTo(3 * cellAreaKm2, within(1e-9));
    }

    @Test
    void excludedCellsAreNeitherDeadNorConnecting() {
        // A dead band split by an excluded column (e.g. a no-build zone in the middle)
        Result result = grid(
                "#####",
                "#####");
        boolean[] excluded = new boolean[10];
        excluded[2] = true; // row 0, column 2
        excluded[7] = true; // row 1, column 2

        List<DeadZone> zones = detector.findAll(result, areaOf(2, 5), excluded);

        assertThat(zones).extracting(DeadZone::cellCount).containsExactly(4, 4);
        assertThat(zones).allSatisfy(zone -> assertThat(zone.cells())
                .noneMatch(cell -> columnOf(cell.longitude()) == 2));
    }

    @Test
    void fullyExcludedDeadAreaHasNoDeadZone() {
        Result result = grid("##", "##");
        boolean[] excluded = {true, true, true, true};

        assertThat(detector.findLargest(result, areaOf(2, 2), excluded)).isEmpty();
    }

    @Test
    @Timeout(2)
    void hugeZonesDoNotOverflowTheStack() {
        // 400 × 400 = 160 000 connected dead cells: a recursive flood fill would throw StackOverflowError
        String row = "#".repeat(400);
        String[] rows = new String[400];
        Arrays.fill(rows, row);

        DeadZone zone = detector.findLargest(grid(rows), areaOf(400, 400)).orElseThrow();

        assertThat(zone.cellCount()).isEqualTo(160_000);
    }
}
