package com.spectrumsim.service.coverage;

import com.spectrumsim.config.CacheConfig;
import com.spectrumsim.dto.CoverageResponse;
import com.spectrumsim.entity.Project;
import com.spectrumsim.entity.Tower;
import com.spectrumsim.exception.ResourceNotFoundException;
import com.spectrumsim.mapper.CoverageMapper;
import com.spectrumsim.repository.ProjectRepository;
import com.spectrumsim.repository.TowerRepository;
import com.spectrumsim.service.coverage.CoverageModel.Area;
import com.spectrumsim.service.coverage.CoverageModel.TowerSource;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Loads a project's data and runs the coverage engine. The result is cached per project id.
 * <p>
 * This class does NOT check who is asking: on a cache hit, Spring returns the cached value without even
 * calling the method, so an access check placed here would be skipped. {@link CoverageService} checks
 * ownership first and only then calls this class. Never call it directly from a controller.
 */
@Slf4j
@Component
public class CoverageCalculator {

    private final ProjectRepository projectRepository;
    private final TowerRepository towerRepository;
    private final CoverageEngine coverageEngine;
    private final CoverageMapper coverageMapper;
    private final Clock clock;

    public CoverageCalculator(ProjectRepository projectRepository, TowerRepository towerRepository,
                              CoverageEngine coverageEngine, CoverageMapper coverageMapper, Clock clock) {
        this.projectRepository = projectRepository;
        this.towerRepository = towerRepository;
        this.coverageEngine = coverageEngine;
        this.coverageMapper = coverageMapper;
        this.clock = clock;
    }

    // sync = true: if several requests miss the cache for the same project at the same time, only one
    // calculates; the others wait for its result instead of each computing the same grid ("cache stampede")
    @Cacheable(cacheNames = CacheConfig.COVERAGE, key = "#projectId", sync = true)
    @Transactional(readOnly = true)
    public CoverageResponse calculate(Long projectId) {
        log.info("Coverage cache miss for project id={}: calculating", projectId);
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> ResourceNotFoundException.of("Project", projectId));
        List<Tower> towers = towerRepository.findAllByProjectIdOrderByIdAsc(projectId);

        CoverageModel.Result result = coverageEngine.compute(Area.of(project),
                towers.stream().map(TowerSource::of).toList());
        BigDecimal totalCost = towers.stream().map(Tower::getCost).reduce(BigDecimal.ZERO, BigDecimal::add);
        return coverageMapper.toResponse(projectId, result, towers.size(), totalCost, clock.instant());
    }
}
