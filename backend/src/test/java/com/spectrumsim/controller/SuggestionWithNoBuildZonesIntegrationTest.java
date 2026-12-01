package com.spectrumsim.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.spectrumsim.TestcontainersConfiguration;
import com.spectrumsim.repository.UserRepository;
import com.spectrumsim.service.JwtService;
import com.spectrumsim.support.TestUsers;
import com.spectrumsim.support.TestUsers.TestUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

/**
 * The suggestion never places a tower in a no-build zone. A coastal project: the western half is "sea"
 * (lng 76.88-76.94), which without a zone would be the largest dead zone.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class SuggestionWithNoBuildZonesIntegrationTest {

    private static final double SEA_MAX_LNG = 76.94;

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private JwtService jwtService;
    @Autowired
    private ObjectMapper objectMapper;

    private TestUser owner;
    private long projectId;

    @BeforeEach
    void createCoastalProject() throws Exception {
        owner = new TestUsers(userRepository, jwtService).create("Owner");
        String json = mockMvc.perform(post("/api/v1/projects").header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Coast", "minLat": 8.44, "minLng": 76.88, "maxLat": 8.56, "maxLng": 77.00}"""))
                .andReturn().getResponse().getContentAsString();
        projectId = ((Number) JsonPath.read(json, "$.id")).longValue();
    }

    private void addSeaZone() throws Exception {
        mockMvc.perform(post("/api/v1/projects/" + projectId + "/no-build-zones").header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Sea", "minLat": 8.44, "minLng": 76.88, "maxLat": 8.56, "maxLng": %s}"""
                                .formatted(SEA_MAX_LNG)))
                .andExpect(status().isCreated());
    }

    private String suggest() throws Exception {
        return mockMvc.perform(post("/api/v1/projects/" + projectId + "/suggest").header("Authorization", owner.bearer()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    private void accept(String suggestion) throws Exception {
        Object tower = JsonPath.read(suggestion, "$.tower");
        mockMvc.perform(post("/api/v1/projects/" + projectId + "/towers").header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(tower)))
                .andExpect(status().isCreated()); // would be 400 if the tower were inside the zone
    }

    @Test
    void suggestionsNeverLandInTheZoneAndTargetTheBuildableArea() throws Exception {
        addSeaZone();

        for (int round = 0; round < 4; round++) {
            String suggestion = suggest();
            if (!(boolean) JsonPath.read(suggestion, "$.found")) {
                break;
            }
            double lng = ((Number) JsonPath.read(suggestion, "$.tower.longitude")).doubleValue();
            double zoneCenterLng = ((Number) JsonPath.read(suggestion, "$.deadZone.centerLongitude")).doubleValue();
            assertThat(lng).as("round %d: tower outside the sea", round).isGreaterThan(SEA_MAX_LNG);
            assertThat(zoneCenterLng).as("round %d: targets land", round).isGreaterThan(SEA_MAX_LNG);
            accept(suggestion);
        }
    }

    @Test
    void withoutTheZoneTheSameProjectWouldTargetTheWholeArea() throws Exception {
        // Control experiment: the empty project's largest dead zone is the whole area, including the "sea"
        String suggestion = suggest();

        int cellsWithoutZone = ((Number) JsonPath.read(suggestion, "$.deadZone.cellCount")).intValue();
        addSeaZone();
        int cellsWithZone = ((Number) JsonPath.read(suggest(), "$.deadZone.cellCount")).intValue();

        assertThat(cellsWithZone).isLessThan(cellsWithoutZone * 6 / 10); // the sea half is no longer a target
    }

    @Test
    void whenOnlyTheZoneIsUncoveredThereIsNothingToSuggest() throws Exception {
        addSeaZone();
        // Two LTE towers cover the whole land half
        for (String lat : new String[] {"8.47", "8.53"}) {
            mockMvc.perform(post("/api/v1/projects/" + projectId + "/towers").header("Authorization", owner.bearer())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"name": "LTE", "latitude": %s, "longitude": 76.97, "type": "FOUR_G_LTE"}"""
                                    .formatted(lat)))
                    .andExpect(status().isCreated());
        }

        mockMvc.perform(post("/api/v1/projects/" + projectId + "/suggest").header("Authorization", owner.bearer()))
                .andExpect(jsonPath("$.found").value(false))
                .andExpect(jsonPath("$.message").value(
                        "No dead zones outside the no-build zones: every buildable area already has coverage."));
    }
}
