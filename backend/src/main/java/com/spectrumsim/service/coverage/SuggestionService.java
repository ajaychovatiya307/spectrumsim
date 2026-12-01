package com.spectrumsim.service.coverage;

import com.spectrumsim.dto.AuthenticatedUser;
import com.spectrumsim.dto.SuggestionResponse;
import com.spectrumsim.dto.SuggestionResponse.DeadZoneResponse;
import com.spectrumsim.dto.TowerRequest;
import com.spectrumsim.entity.Project;
import com.spectrumsim.entity.TowerType;
import com.spectrumsim.exception.InvalidRequestException;
import com.spectrumsim.repository.NoBuildZoneRepository;
import com.spectrumsim.repository.TowerRepository;
import com.spectrumsim.service.ProjectService;
import com.spectrumsim.service.TowerService;
import com.spectrumsim.service.coverage.CoverageModel.Area;
import com.spectrumsim.service.coverage.CoverageModel.Result;
import com.spectrumsim.service.coverage.CoverageModel.TowerSource;
import com.spectrumsim.service.coverage.DeadZoneDetector.DeadZone;
import com.spectrumsim.service.coverage.TowerSuggester.Candidate;
import com.spectrumsim.service.coverage.TowerSuggester.Suggestion;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Suggests the next tower for a project: finds the largest dead zone, then greedily picks the tower that
 * covers the most of it per rupee. No-build zones are respected: no tower is ever suggested inside one, and
 * the areas inside them are neither targeted nor rewarded. See docs/auto-suggest.md. Does not change any data.
 */
@Slf4j
@Service
public class SuggestionService {

    static final String NO_DEAD_ZONE = "No dead zones: the whole project area already has coverage.";
    static final String NO_DEAD_ZONE_OUTSIDE_NO_BUILD =
            "No dead zones outside the no-build zones: every buildable area already has coverage.";
    static final String NO_IMPROVEMENT = "No single tower can add coverage to the largest dead zone.";

    private final ProjectService projectService;
    private final TowerRepository towerRepository;
    private final NoBuildZoneRepository zoneRepository;
    private final CoverageEngine coverageEngine;
    private final DeadZoneDetector deadZoneDetector;
    private final TowerSuggester towerSuggester;

    public SuggestionService(ProjectService projectService, TowerRepository towerRepository,
                             NoBuildZoneRepository zoneRepository, CoverageEngine coverageEngine,
                             DeadZoneDetector deadZoneDetector, TowerSuggester towerSuggester) {
        this.projectService = projectService;
        this.towerRepository = towerRepository;
        this.zoneRepository = zoneRepository;
        this.coverageEngine = coverageEngine;
        this.deadZoneDetector = deadZoneDetector;
        this.towerSuggester = towerSuggester;
    }

    @Transactional(readOnly = true)
    public SuggestionResponse suggest(AuthenticatedUser user, Long projectId) {
        long start = System.nanoTime();
        Project project = projectService.getOwnedProject(user, projectId);
        List<TowerSource> towers = towerRepository.findAllByProjectIdOrderByIdAsc(projectId).stream()
                .map(TowerSource::of).toList();
        if (towers.size() >= TowerService.MAX_TOWERS_PER_PROJECT) {
            throw new InvalidRequestException("A project can have at most " + TowerService.MAX_TOWERS_PER_PROJECT
                    + " towers, so no further tower can be suggested");
        }

        Area area = Area.of(project);
        List<Area> noBuildZones = zoneRepository.findAllByProjectIdOrderByIdAsc(projectId).stream()
                .map(Area::of).toList();
        Result before = coverageEngine.compute(area, towers);
        // Cells inside no-build zones (e.g. the sea) are not gaps to fill
        boolean[] excluded = CoverageModel.excludedCells(before, noBuildZones);
        Optional<DeadZone> zone = deadZoneDetector.findLargest(before, area, excluded);
        if (zone.isEmpty()) {
            String reason = before.deadZoneCells() > 0 ? NO_DEAD_ZONE_OUTSIDE_NO_BUILD : NO_DEAD_ZONE;
            return notFound(reason, before, null, 0, start);
        }

        Suggestion suggestion = towerSuggester.suggest(before, area, zone.get(), noBuildZones, excluded);
        if (suggestion.best().isEmpty()) {
            return notFound(NO_IMPROVEMENT, before, zone.get(), suggestion.evaluated(), start);
        }

        Candidate best = suggestion.best().get();
        List<TowerSource> withSuggestion = new ArrayList<>(towers);
        withSuggestion.add(best.toSource());
        // Exact "after" value: one full recalculation, only for the winner
        Result after = coverageEngine.compute(area, withSuggestion);
        long elapsedMs = elapsedMs(start);
        log.info("Suggested {} at ({}, {}) for project id={}: {}% → {}% ({} candidates, {} ms)",
                best.type(), best.latitude(), best.longitude(), projectId, before.coveragePercent(),
                after.coveragePercent(), suggestion.evaluated(), elapsedMs);

        TowerType type = best.type();
        TowerRequest tower = new TowerRequest("Suggested " + type.label() + " " + (towers.size() + 1),
                best.latitude(), best.longitude(), type, type.defaultFrequencyMHz(),
                type.defaultTransmitPowerDbm(), type.defaultRangeKm(), type.defaultCost());
        return new SuggestionResponse(true,
                "Covers " + best.newlyCoveredCells() + " cells that had no coverage before.", tower,
                before.coveragePercent(), after.coveragePercent(),
                Math.round((after.coveragePercent() - before.coveragePercent()) * 10) / 10.0,
                type.defaultCost(), toResponse(zone.get()), suggestion.evaluated(), elapsedMs);
    }

    private static SuggestionResponse notFound(String message, Result before, DeadZone zone, int evaluated,
                                               long start) {
        return new SuggestionResponse(false, message, null, before.coveragePercent(), before.coveragePercent(),
                0, BigDecimal.ZERO, zone == null ? null : toResponse(zone), evaluated, elapsedMs(start));
    }

    private static DeadZoneResponse toResponse(DeadZone zone) {
        return new DeadZoneResponse(zone.cellCount(), Math.round(zone.areaKm2() * 100) / 100.0,
                zone.centerLatitude(), zone.centerLongitude());
    }

    private static long elapsedMs(long start) {
        return (System.nanoTime() - start) / 1_000_000;
    }
}
