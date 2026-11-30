package com.spectrumsim.service.coverage;

import com.spectrumsim.config.CacheConfig;
import com.spectrumsim.dto.AuthenticatedUser;
import com.spectrumsim.dto.CoverageResponse;
import com.spectrumsim.service.ProjectService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;

/**
 * Entry point for coverage requests: checks access, then returns the (cached) calculation.
 * The access check runs on every request, also when the result comes from the cache.
 */
@Slf4j
@Service
public class CoverageService {

    private final ProjectService projectService;
    private final CoverageCalculator coverageCalculator;
    private final CacheManager cacheManager;

    public CoverageService(ProjectService projectService, CoverageCalculator coverageCalculator,
                           CacheManager cacheManager) {
        this.projectService = projectService;
        this.coverageCalculator = coverageCalculator;
        this.cacheManager = cacheManager;
    }

    public CoverageResponse getCoverage(AuthenticatedUser user, Long projectId) {
        // 404 / 403 before anything is read from the cache
        projectService.getOwnedProject(user, projectId);

        if (isCached(projectId)) {
            log.info("Coverage cache hit for project id={}", projectId);
        }
        return coverageCalculator.calculate(projectId);
    }

    private boolean isCached(Long projectId) {
        Cache cache = cacheManager.getCache(CacheConfig.COVERAGE);
        return cache != null && cache.get(projectId) != null;
    }
}
