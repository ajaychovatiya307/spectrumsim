package com.spectrumsim.service.coverage;

import com.spectrumsim.entity.TowerType;
import com.spectrumsim.service.coverage.CoverageModel.Area;
import com.spectrumsim.service.coverage.CoverageModel.Cell;
import com.spectrumsim.service.coverage.CoverageModel.Result;
import com.spectrumsim.service.coverage.CoverageModel.TowerSource;
import com.spectrumsim.service.coverage.DeadZoneDetector.DeadZone;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Service;

/**
 * Greedy choice of the next tower: tries positions in and around a dead zone with every tower type and keeps
 * the one that covers the most dead cells per rupee. See docs/auto-suggest.md, section 2.
 * Stateless and thread-safe.
 */
@Service
public class TowerSuggester {

    /** Points per side of the sampling grid laid over the dead zone. */
    static final int GRID_POINTS_PER_SIDE = 5;
    /** The sampling grid extends this share of the zone's size beyond each side ("in and around"). */
    static final double GRID_MARGIN = 0.2;
    /** Dead cells sampled evenly from the zone, so odd shapes are covered too. */
    static final int ZONE_SAMPLES = 24;

    /**
     * One evaluated option.
     *
     * @param newlyCoveredCells dead cells this tower would cover
     * @param score             newlyCoveredCells per rupee (higher is better)
     */
    public record Candidate(double latitude, double longitude, TowerType type, int newlyCoveredCells, double score) {

        public TowerSource toSource() {
            return source(latitude, longitude, type);
        }
    }

    /**
     * @param best      the winning candidate, or empty if no candidate covers any dead cell
     * @param evaluated how many position × type combinations were scored
     */
    public record Suggestion(Optional<Candidate> best, int evaluated) {
    }

    private final CoverageEngine coverageEngine;

    public TowerSuggester(CoverageEngine coverageEngine) {
        this.coverageEngine = coverageEngine;
    }

    public Suggestion suggest(Result baseline, Area area, DeadZone zone) {
        return suggest(baseline, area, zone, List.of(), new boolean[baseline.cells().size()]);
    }

    /**
     * @param noBuildZones rectangles where no candidate may stand
     * @param excluded     cells inside those zones (see CoverageModel.excludedCells); covering them adds nothing
     */
    public Suggestion suggest(Result baseline, Area area, DeadZone zone, List<Area> noBuildZones,
                              boolean[] excluded) {
        List<Candidate> candidates = evaluateAll(baseline, area, zone, noBuildZones, excluded);
        Optional<Candidate> best = candidates.stream()
                .filter(candidate -> candidate.newlyCoveredCells() > 0)
                // max() keeps the FIRST of equal elements, so earlier candidates (zone centre first) win full ties
                .max(Comparator.comparingDouble(Candidate::score)
                        .thenComparingInt(Candidate::newlyCoveredCells)
                        .thenComparing(c -> c.type().defaultCost(), Comparator.reverseOrder()));
        return new Suggestion(best, candidates.size());
    }

    /** Scores every candidate position with every tower type. Package-private for tests. */
    List<Candidate> evaluateAll(Result baseline, Area area, DeadZone zone) {
        return evaluateAll(baseline, area, zone, List.of(), new boolean[baseline.cells().size()]);
    }

    List<Candidate> evaluateAll(Result baseline, Area area, DeadZone zone, List<Area> noBuildZones,
                                boolean[] excluded) {
        List<Candidate> candidates = new ArrayList<>();
        for (double[] position : candidatePositions(zone, area, noBuildZones)) {
            for (TowerType type : TowerType.values()) {
                int gain = coverageEngine.countNewlyCoveredCells(baseline, area,
                        source(position[0], position[1], type), excluded);
                double score = gain / type.defaultCost().doubleValue();
                candidates.add(new Candidate(position[0], position[1], type, gain, score));
            }
        }
        return candidates;
    }

    /**
     * Positions worth trying, centre first: the zone's centre cell, a 5 × 5 grid over the zone's bounding box
     * stretched by 20 % per side, and up to 24 of the zone's own cells. Duplicates, positions outside the
     * project area and positions inside a no-build zone (where towers are not allowed) are dropped.
     * Package-private for tests.
     */
    static List<double[]> candidatePositions(DeadZone zone, Area area) {
        return candidatePositions(zone, area, List.of());
    }

    static List<double[]> candidatePositions(DeadZone zone, Area area, List<Area> noBuildZones) {
        Set<String> seen = new LinkedHashSet<>();
        List<double[]> positions = new ArrayList<>();

        add(positions, seen, area, noBuildZones, zone.centerLatitude(), zone.centerLongitude());

        double latMargin = (zone.maxLat() - zone.minLat()) * GRID_MARGIN;
        double lngMargin = (zone.maxLng() - zone.minLng()) * GRID_MARGIN;
        double south = zone.minLat() - latMargin;
        double west = zone.minLng() - lngMargin;
        double latStep = (zone.maxLat() - zone.minLat() + 2 * latMargin) / (GRID_POINTS_PER_SIDE - 1);
        double lngStep = (zone.maxLng() - zone.minLng() + 2 * lngMargin) / (GRID_POINTS_PER_SIDE - 1);
        for (int i = 0; i < GRID_POINTS_PER_SIDE; i++) {
            for (int j = 0; j < GRID_POINTS_PER_SIDE; j++) {
                add(positions, seen, area, noBuildZones, south + i * latStep, west + j * lngStep);
            }
        }

        List<Cell> cells = zone.cells();
        int step = Math.max(1, cells.size() / ZONE_SAMPLES);
        for (int i = 0; i < cells.size(); i += step) {
            add(positions, seen, area, noBuildZones, cells.get(i).latitude(), cells.get(i).longitude());
        }
        return positions;
    }

    private static void add(List<double[]> positions, Set<String> seen, Area area, List<Area> noBuildZones,
                            double lat, double lng) {
        // 6 decimals ≈ 0.1 m: rounding makes the position the API returns identical to the one evaluated
        double latitude = Math.round(lat * 1e6) / 1e6;
        double longitude = Math.round(lng * 1e6) / 1e6;
        boolean allowed = area.contains(latitude, longitude)
                && noBuildZones.stream().noneMatch(zone -> zone.contains(latitude, longitude));
        if (allowed && seen.add(latitude + "," + longitude)) {
            positions.add(new double[] {latitude, longitude});
        }
    }

    private static TowerSource source(double latitude, double longitude, TowerType type) {
        return new TowerSource(latitude, longitude, type.defaultTransmitPowerDbm(), type.antennaGainDbi(),
                type.defaultFrequencyMHz(), type.defaultRangeKm());
    }
}
