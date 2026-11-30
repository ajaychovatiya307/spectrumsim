package com.spectrumsim.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import com.spectrumsim.dto.CoverageResponse;
import java.util.List;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.cache.transaction.TransactionAwareCacheManagerProxy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Spring Cache with Caffeine as the in-memory store.
 * <ul>
 *   <li>{@value #COVERAGE}: coverage results per project id; evicted whenever a tower or the project changes.</li>
 * </ul>
 * The cache is bounded by the total number of grid cells it holds (a memory budget, see
 * {@link CoverageCacheProperties}) and entries expire after a configured time, so memory stays predictable
 * even with many large projects.
 */
@Configuration
@EnableCaching
@EnableConfigurationProperties(CoverageCacheProperties.class)
public class CacheConfig {

    public static final String COVERAGE = "coverage";

    @Bean
    public CacheManager cacheManager(CoverageCacheProperties cacheProperties, CoverageProperties coverageProperties) {
        if (cacheProperties.maxCells() < coverageProperties.maxCells()) {
            // A single maximum-size grid would weigh more than the whole cache and never be kept
            throw new IllegalStateException("app.cache.coverage.max-cells (" + cacheProperties.maxCells()
                    + ") must be at least app.coverage.max-cells (" + coverageProperties.maxCells() + ")");
        }
        CaffeineCacheManager caffeine = new CaffeineCacheManager();
        caffeine.setCaffeine(Caffeine.newBuilder()
                // Budget in cells, not entries: a big project "weighs" more than a small one
                .maximumWeight(cacheProperties.maxCells())
                .weigher((Object key, Object value) -> weightOf(value))
                .expireAfterWrite(cacheProperties.expireAfterWrite())
                // Hit/miss counts are exposed through Actuator metrics (cache.gets)
                .recordStats());
        // Fixed list: a typo in a cache name fails instead of silently creating a new cache
        caffeine.setCacheNames(List.of(COVERAGE));
        caffeine.setAllowNullValues(false);
        // Evictions and puts made inside a database transaction are applied only after it commits.
        // Otherwise a request arriving between "evict" and "commit" could cache the old data again.
        return new TransactionAwareCacheManagerProxy(caffeine);
    }

    /** Weight of a cached value: its number of grid cells (at least 1). */
    static int weightOf(Object value) {
        return value instanceof CoverageResponse response ? Math.max(1, response.cells().size()) : 1;
    }
}
