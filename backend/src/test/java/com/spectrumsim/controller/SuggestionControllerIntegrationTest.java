package com.spectrumsim.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.spectrumsim.TestcontainersConfiguration;
import com.spectrumsim.repository.UserRepository;
import com.spectrumsim.service.JwtService;
import com.spectrumsim.support.TestUsers;
import com.spectrumsim.support.TestUsers.TestUser;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

/** Suggestion API with the real engine and PostgreSQL. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class SuggestionControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private JwtService jwtService;
    @Autowired
    private ObjectMapper objectMapper;

    private TestUser owner;
    private TestUser otherUser;

    @BeforeEach
    void createUsers() {
        TestUsers users = new TestUsers(userRepository, jwtService);
        owner = users.create("Owner");
        otherUser = users.create("Other");
    }

    private long createProject(double minLat, double minLng, double maxLat, double maxLng) throws Exception {
        String json = mockMvc.perform(post("/api/v1/projects").header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Plan", "minLat": %s, "minLng": %s, "maxLat": %s, "maxLng": %s}"""
                                .formatted(minLat, minLng, maxLat, maxLng)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }

    private String suggest(long projectId) throws Exception {
        return mockMvc.perform(post("/api/v1/projects/" + projectId + "/suggest").header("Authorization", owner.bearer()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    @Test
    void emptyProjectGetsAnLteTowerThatRaisesCoverage() throws Exception {
        long projectId = createProject(8.44, 76.88, 8.56, 77.00);

        mockMvc.perform(post("/api/v1/projects/" + projectId + "/suggest").header("Authorization", owner.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.found").value(true))
                .andExpect(jsonPath("$.tower.type").value("FOUR_G_LTE"))
                .andExpect(jsonPath("$.tower.name").value("Suggested 4G LTE 1"))
                .andExpect(jsonPath("$.tower.rangeKm").value(5.0))
                .andExpect(jsonPath("$.coverageBeforePercent").value(0.0))
                .andExpect(jsonPath("$.coverageAfterPercent", greaterThan(30.0)))
                .andExpect(jsonPath("$.coverageGainPercent", greaterThan(30.0)))
                .andExpect(jsonPath("$.addedCost").value(2500000))
                .andExpect(jsonPath("$.deadZone.cellCount", greaterThan(4000)))
                .andExpect(jsonPath("$.deadZone.areaKm2", greaterThan(100.0)))
                .andExpect(jsonPath("$.candidatesEvaluated", greaterThan(50)))
                .andExpect(jsonPath("$.calculationTimeMs", notNullValue()));
    }

    @Test
    void acceptingTheSuggestionGivesExactlyThePromisedCoverage() throws Exception {
        long projectId = createProject(8.44, 76.88, 8.56, 77.00);
        mockMvc.perform(post("/api/v1/projects/" + projectId + "/towers").header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Existing", "latitude": 8.47, "longitude": 76.91, "type": "FIVE_G_MIDBAND"}"""))
                .andExpect(status().isCreated());

        String suggestion = suggest(projectId);
        Map<String, Object> tower = JsonPath.read(suggestion, "$.tower");
        double promised = ((Number) JsonPath.read(suggestion, "$.coverageAfterPercent")).doubleValue();

        // "Accept" = post the suggested tower to the normal tower API
        mockMvc.perform(post("/api/v1/projects/" + projectId + "/towers").header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(tower)))
                .andExpect(status().isCreated());

        String coverage = mockMvc.perform(get("/api/v1/projects/" + projectId + "/coverage")
                        .header("Authorization", owner.bearer()))
                .andReturn().getResponse().getContentAsString();
        assertThat(((Number) JsonPath.read(coverage, "$.summary.coveragePercent")).doubleValue()).isEqualTo(promised);
        assertThat(((Number) JsonPath.read(coverage, "$.summary.towerCount")).intValue()).isEqualTo(2);
    }

    @Test
    void repeatedSuggestionsKeepImprovingCoverageGreedily() throws Exception {
        long projectId = createProject(8.44, 76.88, 8.56, 77.00);
        double previous = 0;
        for (int step = 0; step < 3; step++) {
            String suggestion = suggest(projectId);
            double after = ((Number) JsonPath.read(suggestion, "$.coverageAfterPercent")).doubleValue();
            assertThat(after).isGreaterThan(previous);
            previous = after;
            mockMvc.perform(post("/api/v1/projects/" + projectId + "/towers").header("Authorization", owner.bearer())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(JsonPath.read(suggestion, "$.tower"))))
                    .andExpect(status().isCreated());
        }
    }

    @Test
    void fullyCoveredProjectGetsNoSuggestion() throws Exception {
        // ~2 km square with an LTE tower (5 km range) in the middle: nothing left to cover
        long projectId = createProject(8.49, 76.93, 8.51, 76.95);
        mockMvc.perform(post("/api/v1/projects/" + projectId + "/towers").header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Centre", "latitude": 8.50, "longitude": 76.94, "type": "FOUR_G_LTE"}"""))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/projects/" + projectId + "/suggest").header("Authorization", owner.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.found").value(false))
                .andExpect(jsonPath("$.message").value("No dead zones: the whole project area already has coverage."))
                .andExpect(jsonPath("$.tower", nullValue()))
                .andExpect(jsonPath("$.coverageBeforePercent").value(100.0))
                .andExpect(jsonPath("$.addedCost").value(0));
    }

    @Test
    void suggestionDoesNotCreateAnything() throws Exception {
        long projectId = createProject(8.44, 76.88, 8.56, 77.00);

        suggest(projectId);

        mockMvc.perform(get("/api/v1/projects/" + projectId + "/towers").header("Authorization", owner.bearer()))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void otherUsersMissingProjectsAndMissingTokenAreRejected() throws Exception {
        long projectId = createProject(8.44, 76.88, 8.56, 77.00);

        mockMvc.perform(post("/api/v1/projects/" + projectId + "/suggest").header("Authorization", otherUser.bearer()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/projects/999999999/suggest").header("Authorization", owner.bearer()))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/projects/" + projectId + "/suggest"))
                .andExpect(status().isUnauthorized());
    }
}
