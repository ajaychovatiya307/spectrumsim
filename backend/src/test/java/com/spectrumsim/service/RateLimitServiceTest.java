package com.spectrumsim.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.spectrumsim.config.RateLimitProperties;
import com.spectrumsim.service.RateLimitService.RateLimitResult;
import com.spectrumsim.support.MutableClock;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Token bucket behaviour with a controllable clock (no sleeping). */
class RateLimitServiceTest {

    private MutableClock clock;
    private RateLimitService rateLimitService;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(Instant.parse("2026-01-15T10:00:00Z"));
        // 3 requests, fully refilled over 60 seconds (one token every 20 seconds)
        rateLimitService = new RateLimitService(new RateLimitProperties(3, Duration.ofSeconds(60)), clock);
    }

    @Test
    void allowsUpToCapacityThenBlocks() {
        assertThat(rateLimitService.tryConsume("login:1.2.3.4").remainingTokens()).isEqualTo(2);
        assertThat(rateLimitService.tryConsume("login:1.2.3.4").remainingTokens()).isEqualTo(1);
        assertThat(rateLimitService.tryConsume("login:1.2.3.4").allowed()).isTrue();

        RateLimitResult blocked = rateLimitService.tryConsume("login:1.2.3.4");

        assertThat(blocked.allowed()).isFalse();
        assertThat(blocked.retryAfter()).isEqualTo(Duration.ofSeconds(20));
    }

    @Test
    void keysAreIndependent() {
        for (int i = 0; i < 3; i++) {
            rateLimitService.tryConsume("login:1.2.3.4");
        }

        assertThat(rateLimitService.tryConsume("login:1.2.3.4").allowed()).isFalse();
        assertThat(rateLimitService.tryConsume("login:5.6.7.8").allowed()).isTrue();
        assertThat(rateLimitService.tryConsume("register:1.2.3.4").allowed()).isTrue();
    }

    @Test
    void tokensComeBackGraduallyOverTime() {
        for (int i = 0; i < 3; i++) {
            rateLimitService.tryConsume("login:1.2.3.4");
        }
        assertThat(rateLimitService.tryConsume("login:1.2.3.4").allowed()).isFalse();

        clock.advance(Duration.ofSeconds(20)); // one token refilled

        assertThat(rateLimitService.tryConsume("login:1.2.3.4").allowed()).isTrue();
        assertThat(rateLimitService.tryConsume("login:1.2.3.4").allowed()).isFalse();
    }

    @Test
    void invalidConfigurationIsRefused() {
        assertThatThrownBy(() -> new RateLimitProperties(0, Duration.ofMinutes(1)))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new RateLimitProperties(5, Duration.ZERO))
                .isInstanceOf(IllegalStateException.class);
    }
}
