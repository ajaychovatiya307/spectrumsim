package com.spectrumsim.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Provides the application {@link Clock}. Code that needs "now" asks for this bean instead of
 * calling {@code Instant.now()} directly, so tests can use a fixed or moving clock.
 */
@Configuration
public class TimeConfig {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
