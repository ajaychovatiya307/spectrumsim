package com.spectrumsim.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Rate limit for the public auth endpoints (register, login, refresh), from {@code app.rate-limit.auth.*}.
 * Each client IP gets {@code capacity} requests per endpoint, refilled gradually over {@code refillPeriod}.
 *
 * @param capacity     maximum requests in a burst
 * @param refillPeriod time in which the full capacity is refilled
 */
@ConfigurationProperties(prefix = "app.rate-limit.auth")
public record RateLimitProperties(long capacity, Duration refillPeriod) {

    public RateLimitProperties {
        if (capacity < 1) {
            throw new IllegalStateException("app.rate-limit.auth.capacity must be at least 1");
        }
        if (refillPeriod == null || refillPeriod.isZero() || refillPeriod.isNegative()) {
            throw new IllegalStateException("app.rate-limit.auth.refill-period must be a positive duration");
        }
    }
}
