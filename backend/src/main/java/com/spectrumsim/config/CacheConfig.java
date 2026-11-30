package com.spectrumsim.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import java.time.Duration;
import java.util.List;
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
 * Each cache is bounded (max entries) and entries expire after an hour as a safety net, so memory stays
 * predictable even if an eviction were ever missed.
 */
@Configuration
@EnableCaching
public class CacheConfig {

    public static final String COVERAGE = "coverage";

    static final int MAX_ENTRIES = 200;
    static final Duration EXPIRE_AFTER_WRITE = Duration.ofHours(1);

    @Bean
    public CacheManager cacheManager() {
        CaffeineCacheManager caffeine = new CaffeineCacheManager();
        caffeine.setCaffeine(Caffeine.newBuilder()
                .maximumSize(MAX_ENTRIES)
                .expireAfterWrite(EXPIRE_AFTER_WRITE)
                // Hit/miss counts are exposed through Actuator metrics (cache.gets)
                .recordStats());
        // Fixed list: a typo in a cache name fails instead of silently creating a new cache
        caffeine.setCacheNames(List.of(COVERAGE));
        caffeine.setAllowNullValues(false);
        // Evictions and puts made inside a database transaction are applied only after it commits.
        // Otherwise a request arriving between "evict" and "commit" could cache the old data again.
        return new TransactionAwareCacheManagerProxy(caffeine);
    }
}
