package com.spectrumsim.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.spectrumsim.TestcontainersConfiguration;
import com.spectrumsim.repository.TowerRepository;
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
import org.springframework.test.web.servlet.ResultActions;

/** Tower API against the full application and a real PostgreSQL. Project area: lat 8.40-8.60, lng 76.80-77.00. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class TowerControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private TowerRepository towerRepository;
    @Autowired
    private JwtService jwtService;

    private TestUser owner;
    private TestUser otherUser;
    private long projectId;
    private String towersUrl;

    @BeforeEach
    void createProject() throws Exception {
        TestUsers users = new TestUsers(userRepository, jwtService);
        owner = users.create("Owner");
        otherUser = users.create("Other");
        String json = mockMvc.perform(post("/api/v1/projects").header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Grid", "minLat": 8.40, "minLng": 76.80, "maxLat": 8.60, "maxLng": 77.00}"""))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        projectId = ((Number) JsonPath.read(json, "$.id")).longValue();
        towersUrl = "/api/v1/projects/" + projectId + "/towers";
    }

    private static String tower(String name, double lat, double lng, String type) {
        return """
                {"name": "%s", "latitude": %s, "longitude": %s, "type": "%s"}""".formatted(name, lat, lng, type);
    }

    private ResultActions createTower(TestUser user, String body) throws Exception {
        return mockMvc.perform(post(towersUrl).header("Authorization", user.bearer())
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private long createdTowerId(String body) throws Exception {
        String json = createTower(owner, body).andExpect(status().isCreated()).andReturn().getResponse()
                .getContentAsString();
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }

    @Test
    void createWithTypeDefaults() throws Exception {
        createTower(owner, tower("Pattom Macro", 8.52, 76.94, "FIVE_G_MIDBAND"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString(towersUrl + "/")))
                .andExpect(jsonPath("$.projectId").value(projectId))
                .andExpect(jsonPath("$.name").value("Pattom Macro"))
                .andExpect(jsonPath("$.type").value("FIVE_G_MIDBAND"))
                .andExpect(jsonPath("$.frequencyMHz").value(3500.0))
                .andExpect(jsonPath("$.transmitPowerDbm").value(43.0))
                .andExpect(jsonPath("$.rangeKm").value(2.0))
                .andExpect(jsonPath("$.cost").value(3500000));
    }

    @Test
    void createWithCustomValues() throws Exception {
        createTower(owner, """
                {"name": "Custom", "latitude": 8.5, "longitude": 76.9, "type": "FOUR_G_LTE",
                 "frequencyMHz": 2100, "transmitPowerDbm": 40, "rangeKm": 3.5, "cost": 1999999.50}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.frequencyMHz").value(2100.0))
                .andExpect(jsonPath("$.rangeKm").value(3.5))
                .andExpect(jsonPath("$.cost").value(1999999.50));
    }

    @Test
    void towerOutsideTheProjectAreaIsRejected() throws Exception {
        createTower(owner, tower("Too far north", 8.70, 76.90, "FOUR_G_LTE"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("must be inside the project area")));
    }

    @Test
    void invalidValuesAreRejected() throws Exception {
        createTower(owner, """
                {"name": "", "latitude": 8.5, "longitude": 76.9, "rangeKm": 0, "cost": -5}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("name: must not be blank")))
                .andExpect(jsonPath("$.message", containsString("type: must not be null")))
                .andExpect(jsonPath("$.message", containsString("rangeKm: must be greater than 0.0")))
                .andExpect(jsonPath("$.message", containsString("cost: must be greater than or equal to 0")));
        createTower(owner, tower("Unknown type", 8.5, 76.9, "SATELLITE"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listGetUpdateAndDelete() throws Exception {
        long first = createdTowerId(tower("First", 8.50, 76.90, "FOUR_G_LTE"));
        createdTowerId(tower("Second", 8.45, 76.85, "FIVE_G_MMWAVE"));

        mockMvc.perform(get(towersUrl).header("Authorization", owner.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].name").value("First"))
                .andExpect(jsonPath("$[1].type").value("FIVE_G_MMWAVE"));

        // Move the tower (what dragging a marker does)
        mockMvc.perform(put(towersUrl + "/" + first).header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(tower("First", 8.55, 76.95, "FOUR_G_LTE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.latitude").value(8.55))
                .andExpect(jsonPath("$.longitude").value(76.95));

        mockMvc.perform(get(towersUrl + "/" + first).header("Authorization", owner.bearer()))
                .andExpect(jsonPath("$.latitude").value(8.55));

        mockMvc.perform(delete(towersUrl + "/" + first).header("Authorization", owner.bearer()))
                .andExpect(status().isNoContent());
        mockMvc.perform(get(towersUrl).header("Authorization", owner.bearer()))
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void movingATowerOutsideTheAreaIsRejected() throws Exception {
        long id = createdTowerId(tower("Mover", 8.50, 76.90, "FOUR_G_LTE"));

        mockMvc.perform(put(towersUrl + "/" + id).header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(tower("Mover", 8.50, 77.20, "FOUR_G_LTE")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void otherUserGets403OnEveryTowerEndpoint() throws Exception {
        long id = createdTowerId(tower("Private", 8.50, 76.90, "FOUR_G_LTE"));

        mockMvc.perform(get(towersUrl).header("Authorization", otherUser.bearer()))
                .andExpect(status().isForbidden());
        createTower(otherUser, tower("Intruder", 8.5, 76.9, "FOUR_G_LTE"))
                .andExpect(status().isForbidden());
        mockMvc.perform(put(towersUrl + "/" + id).header("Authorization", otherUser.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(tower("Moved", 8.45, 76.85, "FOUR_G_LTE")))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete(towersUrl + "/" + id).header("Authorization", otherUser.bearer()))
                .andExpect(status().isForbidden());
    }

    @Test
    void towerIdFromAnotherProjectIsNotFound() throws Exception {
        long id = createdTowerId(tower("Mine", 8.50, 76.90, "FOUR_G_LTE"));
        String otherProject = mockMvc.perform(post("/api/v1/projects").header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Other", "minLat": 8.40, "minLng": 76.80, "maxLat": 8.60, "maxLng": 77.00}"""))
                .andReturn().getResponse().getContentAsString();
        long otherProjectId = ((Number) JsonPath.read(otherProject, "$.id")).longValue();

        mockMvc.perform(get("/api/v1/projects/" + otherProjectId + "/towers/" + id)
                        .header("Authorization", owner.bearer()))
                .andExpect(status().isNotFound());
    }

    @Test
    void projectShowsTowerCountAndCannotShrinkPastItsTowers() throws Exception {
        createdTowerId(tower("Edge", 8.58, 76.98, "FOUR_G_LTE"));
        createdTowerId(tower("Centre", 8.50, 76.90, "FIVE_G_MIDBAND"));

        mockMvc.perform(get("/api/v1/projects/" + projectId).header("Authorization", owner.bearer()))
                .andExpect(jsonPath("$.towerCount").value(2));
        mockMvc.perform(get("/api/v1/projects").header("Authorization", owner.bearer()))
                .andExpect(jsonPath("$.content[0].towerCount").value(2));

        mockMvc.perform(put("/api/v1/projects/" + projectId).header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Smaller", "minLat": 8.45, "minLng": 76.85, "maxLat": 8.55, "maxLng": 76.95}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "1 tower(s) would be outside the new project area. Move or delete them first."));
    }

    @Test
    void deletingAProjectDeletesItsTowers() throws Exception {
        createdTowerId(tower("Doomed", 8.50, 76.90, "FOUR_G_LTE"));

        mockMvc.perform(delete("/api/v1/projects/" + projectId).header("Authorization", owner.bearer()))
                .andExpect(status().isNoContent());

        assertThat(towerRepository.countByProjectId(projectId)).isZero();
    }

    @Test
    void towerTypesListsAllTypesWithDefaults() throws Exception {
        mockMvc.perform(get("/api/v1/tower-types").header("Authorization", owner.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].type").value("FIVE_G_MMWAVE"))
                .andExpect(jsonPath("$[0].label").value("5G mmWave"))
                .andExpect(jsonPath("$[0].frequencyMHz").value(28000.0))
                .andExpect(jsonPath("$[2].type").value("FOUR_G_LTE"))
                .andExpect(jsonPath("$[2].rangeKm").value(5.0));
    }
}
