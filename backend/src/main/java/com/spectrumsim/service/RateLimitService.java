package com.spectrumsim.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.spectrumsim.config.RateLimitProperties;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import io.github.bucket4j.TimeMeter;
import java.time.Clock;
import java.time.Duration;
import org.springframework.stereotype.Service;

/**
 * In-memory rate limiting with the token bucket algorithm (Bucket4j).
 * <p>
 * Every key (e.g. "login:203.0.113.7") gets a bucket holding {@code capacity} tokens. Each request takes one
 * token; tokens flow back in gradually over the refill period. An empty bucket means "too many requests".
 * <p>
 * Buckets live in a Caffeine cache with a maximum size and expiry, so a flood of different IPs cannot use
 * unlimited memory. Limits are per application instance; several instances would need a shared store
 * (e.g. Redis).
 */
@Service
public class RateLimitService {

    /** Upper bound on tracked keys; the least recently used are dropped first. */
    static final long MAX_TRACKED_KEYS = 100_000;

    /** Outcome of one attempt: allowed or not, and how long to wait if not. */
    public record RateLimitResult(boolean allowed, long remainingTokens, Duration retryAfter) {
    }

    private final RateLimitProperties properties;
    private final TimeMeter timeMeter;
    private final Cache<String, Bucket> buckets;

    public RateLimitService(RateLimitProperties properties, Clock clock) {
        this.properties = properties;
        // Bucket4j reads time from our Clock, so tests can move time forward instead of sleeping
        this.timeMeter = new TimeMeter() {
            @Override
            public long currentTimeNanos() {
                return clock.millis() * 1_000_000L;
            }

            @Override
            public boolean isWallClockBased() {
                return true;
            }
        };
        this.buckets = Caffeine.newBuilder()
                .maximumSize(MAX_TRACKED_KEYS)
                // After this idle time a bucket would be full again anyway, so it can be forgotten
                .expireAfterAccess(properties.refillPeriod())
                .build();
    }

    public RateLimitResult tryConsume(String key) {
        Bucket bucket = buckets.get(key, k -> newBucket());
        ConsumptionProbe probe = bucket.tryConsumeAndReturnRemaining(1);
        if (probe.isConsumed()) {
            return new RateLimitResult(true, probe.getRemainingTokens(), Duration.ZERO);
        }
        return new RateLimitResult(false, 0, Duration.ofNanos(probe.getNanosToWaitForRefill()));
    }

    private Bucket newBucket() {
        return Bucket.builder()
                .addLimit(limit -> limit
                        .capacity(properties.capacity())
                        // "Greedy": tokens come back continuously, not all at once at the end of the period
                        .refillGreedy(properties.capacity(), properties.refillPeriod()))
                .withCustomTimePrecision(timeMeter)
                .build();
    }
}
