package com.spectrumsim.service.coverage;

import static org.assertj.core.api.Assertions.assertThat;

import com.spectrumsim.config.CoverageProperties;
import com.spectrumsim.entity.TowerType;
import com.spectrumsim.service.coverage.CoverageModel.Area;
import com.spectrumsim.service.coverage.CoverageModel.Result;
import com.spectrumsim.service.coverage.CoverageModel.TowerSource;
import com.spectrumsim.service.coverage.DeadZoneDetector.DeadZone;
import com.spectrumsim.service.coverage.TowerSuggester.Candidate;
import com.spectrumsim.service.coverage.TowerSuggester.Suggestion;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** Real engine and detector, no Spring. Default settings: 200 m cells, −85 / −100 dBm, 40 dB loss. */
class TowerSuggesterTest {

    private final CoverageEngine engine = new CoverageEngine(new CoverageProperties(200, 40_000, 40, -85, -100));
    private final DeadZoneDetector detector = new DeadZoneDetector();
    private final TowerSuggester suggester = new TowerSuggester(engine);

    /** ~13 km × 13 km: bigger than any single tower's circle. */
    private static final Area AREA = new Area(8.44, 76.88, 8.56, 77.00);

    private static TowerSource tower(TowerType type, double lat, double lng) {
        return new TowerSource(lat, lng, type.defaultTransmitPowerDbm(), type.antennaGainDbi(),
                type.defaultFrequencyMHz(), type.defaultRangeKm());
    }

    private DeadZone largestZone(Result result) {
        return detector.findLargest(result, AREA).orElseThrow();
    }

    @Test
    void emptyProjectGetsAnLteTowerNearTheCentre() {
        Result empty = engine.compute(AREA, List.of());

        Suggestion suggestion = suggester.suggest(empty, AREA, largestZone(empty));

        Candidate best = suggestion.best().orElseThrow();
        // LTE covers ~1 960 cells for ₹25 L; mid-band ~314 for ₹35 L; mmWave ~20 for ₹15 L
        assertThat(best.type()).isEqualTo(TowerType.FOUR_G_LTE);
        assertThat(best.newlyCoveredCells()).isBetween(1_850, 2_050);
        double distanceToCentreKm = GeoUtils.haversineKm(best.latitude(), best.longitude(), 8.50, 76.94);
        assertThat(distanceToCentreKm).as("a full circle fits only near the middle").isLessThan(1.5);
        assertThat(suggestion.evaluated()).isBetween(60, 160);
    }

    @Test
    void theChoiceReallyIsTheBestScoreOfAllCandidates() {
        Result result = engine.compute(AREA, List.of(tower(TowerType.FOUR_G_LTE, 8.47, 76.91)));
        DeadZone zone = largestZone(result);

        Candidate best = suggester.suggest(result, AREA, zone).best().orElseThrow();
        // Brute force: no evaluated candidate has a better score
        List<Candidate> all = suggester.evaluateAll(result, AREA, zone);
        double bestScore = all.stream().mapToDouble(Candidate::score).max().orElseThrow();

        assertThat(best.score()).isEqualTo(bestScore);
        assertThat(all).contains(best);
    }

    @Test
    void scoreIsNewlyCoveredCellsPerRupee() {
        Result empty = engine.compute(AREA, List.of());

        for (Candidate candidate : suggester.evaluateAll(empty, AREA, largestZone(empty))) {
            assertThat(candidate.score()).isEqualTo(
                    candidate.newlyCoveredCells() / candidate.type().defaultCost().doubleValue());
        }
    }

    @Test
    void newlyCoveredCellsMatchAFullRecalculation() {
        Result before = engine.compute(AREA, List.of(tower(TowerType.FIVE_G_MIDBAND, 8.50, 76.94)));
        TowerSource added = tower(TowerType.FOUR_G_LTE, 8.52, 76.97);
        List<TowerSource> both = new ArrayList<>(List.of(tower(TowerType.FIVE_G_MIDBAND, 8.50, 76.94), added));

        int incremental = engine.countNewlyCoveredCells(before, AREA, added);
        Result after = engine.compute(AREA, both);

        int covered = before.strongCells() + before.weakCells();
        int coveredAfter = after.strongCells() + after.weakCells();
        assertThat(incremental).isEqualTo(coveredAfter - covered);
    }

    @Test
    void aTowerOnAlreadyCoveredGroundAddsNothing() {
        TowerSource existing = tower(TowerType.FOUR_G_LTE, 8.50, 76.94);
        Result result = engine.compute(AREA, List.of(existing));

        // A small cell right next to the LTE mast: everything it reaches is already covered
        assertThat(engine.countNewlyCoveredCells(result, AREA, tower(TowerType.FIVE_G_MMWAVE, 8.50, 76.94)))
                .isZero();
    }

    @Test
    void candidatePositionsStartAtTheZoneCentreAndStayInsideTheArea() {
        Result empty = engine.compute(AREA, List.of());
        DeadZone zone = largestZone(empty);

        List<double[]> positions = TowerSuggester.candidatePositions(zone, AREA);

        assertThat(positions.getFirst()[0]).isEqualTo(Math.round(zone.centerLatitude() * 1e6) / 1e6);
        assertThat(positions.getFirst()[1]).isEqualTo(Math.round(zone.centerLongitude() * 1e6) / 1e6);
        assertThat(positions).allSatisfy(p -> {
            assertThat(p[0]).isBetween(AREA.minLat(), AREA.maxLat());
            assertThat(p[1]).isBetween(AREA.minLng(), AREA.maxLng());
        });
        // No duplicates
        assertThat(positions.stream().map(p -> p[0] + "," + p[1]).distinct().count()).isEqualTo(positions.size());
    }

    @Test
    void mediumZoneIsBestCoveredByAnLteTower() {
        // Three LTE towers leave one 593-cell zone (plus tiny corners)
        Result result = engine.compute(AREA, List.of(
                tower(TowerType.FOUR_G_LTE, 8.475, 76.915), tower(TowerType.FOUR_G_LTE, 8.525, 76.965),
                tower(TowerType.FOUR_G_LTE, 8.475, 76.975)));
        DeadZone zone = largestZone(result);

        Candidate best = suggester.suggest(result, AREA, zone).best().orElseThrow();

        assertThat(zone.cellCount()).isEqualTo(593);
        assertThat(best.type()).isEqualTo(TowerType.FOUR_G_LTE);
    }

    @Test
    void tinyZoneIsBestCoveredByACheapSmallCell() {
        // Five LTE towers leave only gaps of ~10 cells: a bigger tower cannot cover more than the gap,
        // so the cheaper mmWave small cell gives more coverage per rupee (as described in auto-suggest.md)
        Result result = engine.compute(AREA, List.of(
                tower(TowerType.FOUR_G_LTE, 8.455, 76.895), tower(TowerType.FOUR_G_LTE, 8.455, 76.985),
                tower(TowerType.FOUR_G_LTE, 8.545, 76.895), tower(TowerType.FOUR_G_LTE, 8.545, 76.985),
                tower(TowerType.FOUR_G_LTE, 8.50, 76.94)));
        DeadZone zone = largestZone(result);

        Candidate best = suggester.suggest(result, AREA, zone).best().orElseThrow();

        assertThat(zone.cellCount()).isEqualTo(10);
        assertThat(best.type()).isEqualTo(TowerType.FIVE_G_MMWAVE);
        assertThat(best.newlyCoveredCells()).isPositive();
    }

    @Test
    void noCandidateIsEverInsideANoBuildZone() {
        Random random = new Random(7);
        for (int run = 0; run < 25; run++) {
            // Random plan with 0-3 towers and 1-3 random zones
            List<TowerSource> towers = new ArrayList<>();
            for (int t = 0; t < random.nextInt(4); t++) {
                towers.add(tower(TowerType.values()[t % 3], 8.44 + random.nextDouble() * 0.12,
                        76.88 + random.nextDouble() * 0.12));
            }
            List<Area> zones = new ArrayList<>();
            for (int z = 0; z <= random.nextInt(3); z++) {
                double lat = 8.44 + random.nextDouble() * 0.08;
                double lng = 76.88 + random.nextDouble() * 0.08;
                zones.add(new Area(lat, lng, lat + 0.01 + random.nextDouble() * 0.03,
                        lng + 0.01 + random.nextDouble() * 0.03));
            }
            Result result = engine.compute(AREA, towers);
            boolean[] excluded = CoverageModel.excludedCells(result, zones);
            var zone = detector.findLargest(result, AREA, excluded);
            if (zone.isEmpty()) {
                continue;
            }

            List<Candidate> candidates = suggester.evaluateAll(result, AREA, zone.get(), zones, excluded);

            assertThat(candidates).as("run %d", run).allSatisfy(candidate -> assertThat(zones)
                    .noneMatch(z -> z.contains(candidate.latitude(), candidate.longitude())));
        }
    }

    @Test
    void coveringCellsInsideANoBuildZoneEarnsNothing() {
        Result empty = engine.compute(AREA, List.of());
        // One zone over the whole area: every cell is excluded
        List<Area> everywhere = List.of(AREA);
        boolean[] excluded = CoverageModel.excludedCells(empty, everywhere);

        int gain = engine.countNewlyCoveredCells(empty, AREA, tower(TowerType.FOUR_G_LTE, 8.50, 76.94), excluded);

        assertThat(gain).isZero();
        assertThat(detector.findLargest(empty, AREA, excluded)).isEmpty();
    }
}
