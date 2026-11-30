package com.spectrumsim.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Size and lifetime of the coverage cache, from {@code app.cache.coverage.*}.
 * <p>
 * Limited by the total number of cached grid CELLS, not by the number of projects: one cached result costs
 * about 57 bytes per cell (measured), so a 12 000-cell project uses ~0.7 MB and a 40 000-cell one ~2.3 MB.
 * Counting entries would let a handful of large projects use hundreds of MB.
 *
 * @param maxCells         total cells across all cached projects (500 000 ≈ 29 MB)
 * @param expireAfterWrite how long a result may stay cached even without changes (safety net)
 */
@ConfigurationProperties(prefix = "app.cache.coverage")
public record CoverageCacheProperties(long maxCells, Duration expireAfterWrite) {

    public CoverageCacheProperties {
        if (maxCells < 1) {
            throw new IllegalStateException("app.cache.coverage.max-cells must be at least 1");
        }
        if (expireAfterWrite == null || expireAfterWrite.isZero() || expireAfterWrite.isNegative()) {
            throw new IllegalStateException("app.cache.coverage.expire-after-write must be a positive duration");
        }
    }
}
