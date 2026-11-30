package com.spectrumsim.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/** Registers the coverage model settings ({@code app.coverage.*}). */
@Configuration
@EnableConfigurationProperties(CoverageProperties.class)
public class CoverageConfig {
}
