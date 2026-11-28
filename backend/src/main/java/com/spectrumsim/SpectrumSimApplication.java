package com.spectrumsim;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point of the SpectrumSim backend.
 * {@code @SpringBootApplication} turns on auto-configuration and scans every
 * class under the {@code com.spectrumsim} package.
 */
@SpringBootApplication
public class SpectrumSimApplication {

    public static void main(String[] args) {
        SpringApplication.run(SpectrumSimApplication.class, args);
    }
}
