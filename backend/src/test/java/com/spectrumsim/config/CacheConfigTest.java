package com.spectrumsim.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Policy;
import com.spectrumsim.dto.CoverageResponse;
import com.spectrumsim.dto.CoverageResponse.CellResponse;
import com.spectrumsim.service.coverage.CoverageLevel;
import java.time.Duration;
import java.util.Collections;
import org.junit.jupiter.api.Test;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.cache.transaction.TransactionAwareCacheDecorator;

/** The coverage cache is bounded by total cells (a memory budget) and expires entries. */
class CacheConfigTest {

    private static final CoverageProperties COVERAGE = new CoverageProperties(200, 100, 40, -85, -100);

    private static CoverageResponse responseWithCells(long projectId, int cells) {
        CellResponse cell = new CellResponse(8.5, 76.9, -80.0, CoverageLevel.STRONG);
        return new CoverageResponse(projectId, null, Collections.nCopies(cells, cell));
    }

    /** The real Caffeine cache behind Spring's transaction-aware wrapper. */
    @SuppressWarnings("unchecked")
    private static Cache<Object, Object> nativeCache(CacheManager manager) {
        TransactionAwareCacheDecorator decorator =
                (TransactionAwareCacheDecorator) manager.getCache(CacheConfig.COVERAGE);
        return ((CaffeineCache) decorator.getTargetCache()).getNativeCache();
    }

    @Test
    void cacheIsBoundedByTotalCellsNotByNumberOfProjects() {
        CacheManager manager = new CacheConfig().cacheManager(
                new CoverageCacheProperties(250, Duration.ofHours(1)), COVERAGE);
        var cache = manager.getCache(CacheConfig.COVERAGE);

        // 4 projects of 100 cells = 400 cells, but the budget is 250
        for (long id = 1; id <= 4; id++) {
            cache.put(id, responseWithCells(id, 100));
        }
        var nativeCache = nativeCache(manager);
        nativeCache.cleanUp(); // Caffeine evicts asynchronously; force it for the test

        long cachedCells = nativeCache.asMap().values().stream()
                .mapToLong(value -> ((CoverageResponse) value).cells().size()).sum();
        assertThat(cachedCells).isLessThanOrEqualTo(250);
        assertThat(nativeCache.estimatedSize()).isEqualTo(2);
    }

    @Test
    void manySmallProjectsFitInTheSameBudget() {
        CacheManager manager = new CacheConfig().cacheManager(
                new CoverageCacheProperties(250, Duration.ofHours(1)), COVERAGE);
        var cache = manager.getCache(CacheConfig.COVERAGE);

        for (long id = 1; id <= 20; id++) {
            cache.put(id, responseWithCells(id, 10));
        }
        nativeCache(manager).cleanUp();

        assertThat(nativeCache(manager).estimatedSize()).isEqualTo(20);
    }

    @Test
    void entriesExpireAfterTheConfiguredTime() {
        CacheManager manager = new CacheConfig().cacheManager(
                new CoverageCacheProperties(1_000, Duration.ofMinutes(30)), COVERAGE);

        Policy.FixedExpiration<Object, Object> expiry =
                nativeCache(manager).policy().expireAfterWrite().orElseThrow();
        assertThat(expiry.getExpiresAfter()).isEqualTo(Duration.ofMinutes(30));
        assertThat(nativeCache(manager).policy().eviction().orElseThrow().getMaximum()).isEqualTo(1_000);
    }

    @Test
    void cacheMustBeAbleToHoldAtLeastOneMaximumSizeGrid() {
        // max 100 cells per grid, but only 50 cells of cache: the biggest grids would never be cached
        assertThatThrownBy(() -> new CacheConfig().cacheManager(
                new CoverageCacheProperties(50, Duration.ofHours(1)), COVERAGE))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("must be at least app.coverage.max-cells");
    }

    @Test
    void invalidSettingsAreRejected() {
        assertThatThrownBy(() -> new CoverageCacheProperties(0, Duration.ofHours(1)))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new CoverageCacheProperties(1_000, Duration.ZERO))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void weightIsTheNumberOfCells() {
        assertThat(CacheConfig.weightOf(responseWithCells(1, 12_320))).isEqualTo(12_320);
        assertThat(CacheConfig.weightOf(responseWithCells(1, 0))).isEqualTo(1);
        assertThat(CacheConfig.weightOf("something else")).isEqualTo(1);
    }
}
