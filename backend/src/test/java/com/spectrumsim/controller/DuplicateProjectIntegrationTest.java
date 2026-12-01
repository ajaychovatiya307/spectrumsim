package com.spectrumsim.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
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

/** Duplicating a project as "Plan B", with the real database. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class DuplicateProjectIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private JwtService jwtService;

    private TestUser owner;
    private TestUser otherUser;
    private long planA;

    @BeforeEach
    void createPlanA() throws Exception {
        TestUsers users = new TestUsers(userRepository, jwtService);
        owner = users.create("Owner");
        otherUser = users.create("Other");
        String json = mockMvc.perform(post("/api/v1/projects").header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Trivandrum", "description": "Phase 1",
                                 "minLat": 8.44, "minLng": 76.88, "maxLat": 8.56, "maxLng": 77.00}"""))
                .andReturn().getResponse().getContentAsString();
        planA = ((Number) JsonPath.read(json, "$.id")).longValue();
        addTower(planA, "LTE North", 8.53, 76.92, "FOUR_G_LTE");
        mockMvc.perform(post("/api/v1/projects/" + planA + "/towers").header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Custom mid", "latitude": 8.47, "longitude": 76.97, "type": "FIVE_G_MIDBAND",
                                 "rangeKm": 2.5, "cost": 3100000}"""))
                .andExpect(status().isCreated());
    }

    private void addTower(long projectId, String name, double lat, double lng, String type) throws Exception {
        mockMvc.perform(post("/api/v1/projects/" + projectId + "/towers").header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "%s", "latitude": %s, "longitude": %s, "type": "%s"}"""
                                .formatted(name, lat, lng, type)))
                .andExpect(status().isCreated());
    }

    private long duplicate(long projectId) throws Exception {
        String json = mockMvc.perform(post("/api/v1/projects/" + projectId + "/duplicate")
                        .header("Authorization", owner.bearer()))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }

    private double coveragePercent(long projectId) throws Exception {
        String json = mockMvc.perform(get("/api/v1/projects/" + projectId + "/coverage")
                        .header("Authorization", owner.bearer()))
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.summary.coveragePercent")).doubleValue();
    }

    @Test
    void createsPlanBWithTheSameAreaAndCopiesOfAllTowers() throws Exception {
        mockMvc.perform(post("/api/v1/projects/" + planA + "/duplicate").header("Authorization", owner.bearer()))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/v1/projects/")))
                .andExpect(jsonPath("$.name").value("Trivandrum – Plan B"))
                .andExpect(jsonPath("$.description").value("Phase 1"))
                .andExpect(jsonPath("$.minLat").value(8.44))
                .andExpect(jsonPath("$.maxLng").value(77.00))
                .andExpect(jsonPath("$.towerCount").value(2));
    }

    @Test
    void copiedTowersKeepTheirOwnValues() throws Exception {
        long planB = duplicate(planA);

        mockMvc.perform(get("/api/v1/projects/" + planB + "/towers").header("Authorization", owner.bearer()))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].name").value("LTE North"))
                .andExpect(jsonPath("$[1].name").value("Custom mid"))
                .andExpect(jsonPath("$[1].rangeKm").value(2.5))
                .andExpect(jsonPath("$[1].cost").value(3100000.0))
                .andExpect(jsonPath("$[1].projectId").value(planB));
        // Same plan → same coverage
        assertThat(coveragePercent(planB)).isEqualTo(coveragePercent(planA));
    }

    @Test
    void plansAreIndependentAfterCopying() throws Exception {
        long planB = duplicate(planA);
        double before = coveragePercent(planA);

        addTower(planB, "Extra", 8.50, 76.94, "FOUR_G_LTE");

        assertThat(coveragePercent(planB)).isGreaterThan(before);
        assertThat(coveragePercent(planA)).isEqualTo(before);
        mockMvc.perform(get("/api/v1/projects/" + planA).header("Authorization", owner.bearer()))
                .andExpect(jsonPath("$.towerCount").value(2));
    }

    @Test
    void furtherCopiesGetTheNextLetter() throws Exception {
        long planB = duplicate(planA);
        long planC = duplicate(planA);
        long planD = duplicate(planB);

        mockMvc.perform(get("/api/v1/projects/" + planC).header("Authorization", owner.bearer()))
                .andExpect(jsonPath("$.name").value("Trivandrum – Plan C"));
        mockMvc.perform(get("/api/v1/projects/" + planD).header("Authorization", owner.bearer()))
                .andExpect(jsonPath("$.name").value("Trivandrum – Plan D"));
    }

    @Test
    void renamingOriginalDoesNotMatterToExistingCopies() throws Exception {
        long planB = duplicate(planA);
        mockMvc.perform(put("/api/v1/projects/" + planA).header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Renamed", "minLat": 8.44, "minLng": 76.88, "maxLat": 8.56, "maxLng": 77.00}"""))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/projects/" + planB).header("Authorization", owner.bearer()))
                .andExpect(jsonPath("$.name").value("Trivandrum – Plan B"));
    }

    @Test
    void otherUsersCannotDuplicateAndMissingProjectsAre404() throws Exception {
        mockMvc.perform(post("/api/v1/projects/" + planA + "/duplicate").header("Authorization", otherUser.bearer()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/projects/999999999/duplicate").header("Authorization", owner.bearer()))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/projects/" + planA + "/duplicate"))
                .andExpect(status().isUnauthorized());
    }
}
