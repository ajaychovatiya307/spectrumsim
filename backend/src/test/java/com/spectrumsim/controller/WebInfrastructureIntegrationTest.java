package com.spectrumsim.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.spectrumsim.TestcontainersConfiguration;
import com.spectrumsim.config.CorrelationIdFilter;
import com.spectrumsim.dto.AuthenticatedUser;
import com.spectrumsim.entity.Role;
import com.spectrumsim.service.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

/** Full application + real PostgreSQL: health endpoints, error JSON, correlation ID and Swagger UI. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class WebInfrastructureIntegrationTest {

    private static final String UUID_REGEX = "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Test
    void apiHealthReturnsUp() throws Exception {
        mockMvc.perform(get("/api/v1/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.service").value("spectrumsim-backend"))
                .andExpect(jsonPath("$.timestamp", notNullValue()));
    }

    @Test
    void actuatorHealthReportsUpIncludingDatabase() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components.db.status").value("UP"));
    }

    @Test
    void correlationIdFromClientIsEchoedBack() throws Exception {
        mockMvc.perform(get("/api/v1/health").header(CorrelationIdFilter.HEADER_NAME, "test-req-1"))
                .andExpect(header().string(CorrelationIdFilter.HEADER_NAME, "test-req-1"));
    }

    @Test
    void correlationIdIsGeneratedWhenMissing() throws Exception {
        mockMvc.perform(get("/api/v1/health"))
                .andExpect(header().string(CorrelationIdFilter.HEADER_NAME, matchesPattern(UUID_REGEX)));
    }

    @Test
    void unknownEndpointReturnsStandardErrorJson() throws Exception {
        // Authenticated: anonymous callers get 401 for unknown URLs (see JwtSecurityIntegrationTest)
        String token = jwtService.generateAccessToken(new AuthenticatedUser(1L, "user@example.com", Role.USER));
        mockMvc.perform(get("/api/v1/does-not-exist").header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.timestamp", notNullValue()))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("No endpoint GET /api/v1/does-not-exist"))
                .andExpect(jsonPath("$.path").value("/api/v1/does-not-exist"));
    }

    @Test
    void wrongHttpMethodReturns405() throws Exception {
        mockMvc.perform(delete("/api/v1/health"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value(405))
                .andExpect(jsonPath("$.path").value("/api/v1/health"));
    }

    @Test
    void swaggerUiIsAvailable() throws Exception {
        // /swagger-ui.html redirects to the real UI page
        mockMvc.perform(get("/swagger-ui.html"))
                .andExpect(status().is3xxRedirection());
        mockMvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk());
    }

    @Test
    void openApiSpecDocumentsTheHealthEndpoint() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("SpectrumSim API"))
                .andExpect(jsonPath("$.paths['/api/v1/health']", notNullValue()))
                .andExpect(content().string(containsString("Health")));
    }
}
