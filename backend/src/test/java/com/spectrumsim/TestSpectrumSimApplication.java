package com.spectrumsim;

import org.springframework.boot.SpringApplication;

/**
 * Runs the app locally against a throwaway PostgreSQL container (no local DB needed):
 * {@code ./mvnw spring-boot:test-run}
 */
public class TestSpectrumSimApplication {

    public static void main(String[] args) {
        SpringApplication.from(SpectrumSimApplication::main)
                .with(TestcontainersConfiguration.class)
                .run(args);
    }
}
