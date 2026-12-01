package com.spectrumsim.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.spectrumsim.TestcontainersConfiguration;
import com.spectrumsim.repository.NoBuildZoneRepository;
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

/**
 * No-build zone API and the rule "no tower inside a zone", with the real database.
 * Project area: lat 8.44-8.56, lng 76.88-77.00. The "sea" zone covers the western third: lng 76.88-76.92.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class NoBuildZoneControllerIntegrationTest {

    private static final String SEA = """
            {"name": "Arabian Sea", "minLat": 8.44, "minLng": 76.88, "maxLat": 8.56, "maxLng": 76.92}""";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private NoBuildZoneRepository zoneRepository;
    @Autowired
    private JwtService jwtService;

    private TestUser owner;
    private TestUser otherUser;
    private long projectId;
    private String zonesUrl;
    private String towersUrl;

    @BeforeEach
    void createProject() throws Exception {
        TestUsers users = new TestUsers(userRepository, jwtService);
        owner = users.create("Owner");
        otherUser = users.create("Other");
        String json = mockMvc.perform(post("/api/v1/projects").header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Coast", "minLat": 8.44, "minLng": 76.88, "maxLat": 8.56, "maxLng": 77.00}"""))
                .andReturn().getResponse().getContentAsString();
        projectId = ((Number) JsonPath.read(json, "$.id")).longValue();
        zonesUrl = "/api/v1/projects/" + projectId + "/no-build-zones";
        towersUrl = "/api/v1/projects/" + projectId + "/towers";
    }

    private ResultActions createZone(TestUser user, String body) throws Exception {
        return mockMvc.perform(post(zonesUrl).header("Authorization", user.bearer())
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private long createdZoneId(String body) throws Exception {
        String json = createZone(owner, body).andExpect(status().isCreated()).andReturn().getResponse()
                .getContentAsString();
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }

    private ResultActions createTower(double lat, double lng) throws Exception {
        return mockMvc.perform(post(towersUrl).header("Authorization", owner.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name": "T", "latitude": %s, "longitude": %s, "type": "FOUR_G_LTE"}""".formatted(lat, lng)));
    }

    // ---------- CRUD ----------

    @Test
    void createListRenameResizeAndDeleteAZone() throws Exception {
        createZone(owner, SEA)
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString(zonesUrl + "/")))
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.projectId").value(projectId))
                .andExpect(jsonPath("$.name").value("Arabian Sea"))
                .andExpect(jsonPath("$.maxLng").value(76.92));

        String json = mockMvc.perform(get(zonesUrl).header("Authorization", owner.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andReturn().getResponse().getContentAsString();
        long zoneId = ((Number) JsonPath.read(json, "$[0].id")).longValue();

        mockMvc.perform(put(zonesUrl + "/" + zoneId).header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Sea and beach", "minLat": 8.44, "minLng": 76.88, "maxLat": 8.56, "maxLng": 76.93}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Sea and beach"))
                .andExpect(jsonPath("$.maxLng").value(76.93));

        mockMvc.perform(delete(zonesUrl + "/" + zoneId).header("Authorization", owner.bearer()))
                .andExpect(status().isNoContent());
        mockMvc.perform(get(zonesUrl).header("Authorization", owner.bearer()))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void zoneMustBeValidAndInsideTheProjectArea() throws Exception {
        createZone(owner, """
                {"name": "", "minLat": 8.50, "minLng": 76.95, "maxLat": 8.45, "maxLng": 76.96}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("name: must not be blank")))
                .andExpect(jsonPath("$.message", containsString("minLat must be less than maxLat")));
        createZone(owner, """
                {"name": "Too far west", "minLat": 8.44, "minLng": 76.80, "maxLat": 8.56, "maxLng": 76.92}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("The no-build zone must lie inside the project area"));
    }

    @Test
    void zoneCannotBeDrawnOverExistingTowers() throws Exception {
        createTower(8.50, 76.90).andExpect(status().isCreated());

        createZone(owner, SEA)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "1 tower(s) stand inside this no-build zone. Move or delete them first."));
    }

    @Test
    void otherUsersGet403AndZonesOfOtherProjectsAreNotFound() throws Exception {
        long zoneId = createdZoneId(SEA);

        mockMvc.perform(get(zonesUrl).header("Authorization", otherUser.bearer())).andExpect(status().isForbidden());
        createZone(otherUser, SEA).andExpect(status().isForbidden());
        mockMvc.perform(delete(zonesUrl + "/" + zoneId).header("Authorization", otherUser.bearer()))
                .andExpect(status().isForbidden());

        String other = mockMvc.perform(post("/api/v1/projects").header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Other", "minLat": 8.44, "minLng": 76.88, "maxLat": 8.56, "maxLng": 77.00}"""))
                .andReturn().getResponse().getContentAsString();
        long otherProject = ((Number) JsonPath.read(other, "$.id")).longValue();
        mockMvc.perform(delete("/api/v1/projects/" + otherProject + "/no-build-zones/" + zoneId)
                        .header("Authorization", owner.bearer()))
                .andExpect(status().isNotFound());
        mockMvc.perform(get(zonesUrl)).andExpect(status().isUnauthorized());
    }

    // ---------- towers vs. zones ----------

    @Test
    void towerInsideAZoneIsRejectedWithAClearMessage() throws Exception {
        createdZoneId(SEA);

        createTower(8.50, 76.90)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "The tower is inside the no-build zone \"Arabian Sea\". Choose a location outside it."));
        // Exactly on the border counts as inside
        createTower(8.50, 76.92).andExpect(status().isBadRequest());
        // Just outside is fine
        createTower(8.50, 76.93).andExpect(status().isCreated());
    }

    @Test
    void towerCannotBeMovedIntoAZone() throws Exception {
        createdZoneId(SEA);
        String json = createTower(8.50, 76.95).andExpect(status().isCreated()).andReturn().getResponse()
                .getContentAsString();
        long towerId = ((Number) JsonPath.read(json, "$.id")).longValue();

        mockMvc.perform(put(towersUrl + "/" + towerId).header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "T", "latitude": 8.50, "longitude": 76.89, "type": "FOUR_G_LTE"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("inside the no-build zone \"Arabian Sea\"")));
    }

    // ---------- project rules ----------

    @Test
    void projectCannotShrinkSoThatAZoneSticksOut() throws Exception {
        createdZoneId(SEA);

        mockMvc.perform(put("/api/v1/projects/" + projectId).header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Coast", "minLat": 8.44, "minLng": 76.90, "maxLat": 8.56, "maxLng": 77.00}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("1 no-build zone(s) would stick out")));
    }

    @Test
    void duplicatingAProjectCopiesItsZonesAndDeletingItRemovesThem() throws Exception {
        createdZoneId(SEA);

        String copy = mockMvc.perform(post("/api/v1/projects/" + projectId + "/duplicate")
                        .header("Authorization", owner.bearer()))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long copyId = ((Number) JsonPath.read(copy, "$.id")).longValue();
        mockMvc.perform(get("/api/v1/projects/" + copyId + "/no-build-zones").header("Authorization", owner.bearer()))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].name").value("Arabian Sea"));

        mockMvc.perform(delete("/api/v1/projects/" + projectId).header("Authorization", owner.bearer()))
                .andExpect(status().isNoContent());
        assertThat(zoneRepository.countByProjectId(projectId)).isZero();
        assertThat(zoneRepository.countByProjectId(copyId)).isEqualTo(1);
    }
}
