package com.spectrumsim.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * API metadata shown in Swagger UI ({@code /swagger-ui.html}) and the OpenAPI spec ({@code /v3/api-docs}).
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI spectrumSimOpenApi(@Value("${app.version:dev}") String version) {
        return new OpenAPI().info(new Info()
                .title("SpectrumSim API")
                .description("5G tower planning simulator: projects, towers, coverage analysis and tower suggestions.")
                .version(version)
                .license(new License().name("MIT").url("https://opensource.org/licenses/MIT")));
    }
}
