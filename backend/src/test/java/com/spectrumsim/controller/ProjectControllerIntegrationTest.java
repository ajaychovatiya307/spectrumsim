package com.spectrumsim.controller;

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

/** Project API against the full application and a real PostgreSQL. Every test uses fresh users. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ProjectControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private JwtService jwtService;

    private TestUser owner;
    private TestUser otherUser;

    @BeforeEach
    void createUsers() {
        TestUsers users = new TestUsers(userRepository, jwtService);
        owner = users.create("Owner");
        otherUser = users.create("Other");
    }

    private static String body(String name, double minLat, double minLng, double maxLat, double maxLng) {
        return """
                {"name": "%s", "description": "Test area", "minLat": %s, "minLng": %s, "maxLat": %s, "maxLng": %s}"""
                .formatted(name, minLat, minLng, maxLat, maxLng);
    }

    private ResultActions createProject(TestUser user, String name) throws Exception {
        return mockMvc.perform(post("/api/v1/projects").header("Authorization", user.bearer())
                .contentType(MediaType.APPLICATION_JSON).content(body(name, 8.45, 76.88, 8.58, 77.02)));
    }

    private long createdId(TestUser user, String name) throws Exception {
        String json = createProject(user, name).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }

    // ---------- create ----------

    @Test
    void createReturns201WithLocationAndProject() throws Exception {
        createProject(owner, "Trivandrum Rollout")
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/v1/projects/")))
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.name").value("Trivandrum Rollout"))
                .andExpect(jsonPath("$.description").value("Test area"))
                .andExpect(jsonPath("$.minLat").value(8.45))
                .andExpect(jsonPath("$.maxLng").value(77.02))
                .andExpect(jsonPath("$.createdAt", notNullValue()))
                .andExpect(jsonPath("$.updatedAt", notNullValue()));
    }

    @Test
    void createValidatesNameAndCoordinates() throws Exception {
        mockMvc.perform(post("/api/v1/projects").header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "", "minLat": 95, "minLng": 76.8, "maxLat": 8.6}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("name: must not be blank")))
                .andExpect(jsonPath("$.message", containsString("minLat: must be less than or equal to 90.0")))
                .andExpect(jsonPath("$.message", containsString("maxLng: must not be null")));
    }

    @Test
    void createRejectsReversedOrHugeAreas() throws Exception {
        mockMvc.perform(post("/api/v1/projects").header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(body("Reversed", 8.6, 76.8, 8.4, 77.0)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("minLat must be less than maxLat")));
        mockMvc.perform(post("/api/v1/projects").header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(body("Kerala", 8.0, 74.0, 12.0, 78.0)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("at most 2 x 2 degrees")));
    }

    @Test
    void createWithoutTokenReturns401() throws Exception {
        mockMvc.perform(post("/api/v1/projects").contentType(MediaType.APPLICATION_JSON)
                        .content(body("X", 8.45, 76.88, 8.58, 77.02)))
                .andExpect(status().isUnauthorized());
    }

    // ---------- list ----------

    @Test
    void listShowsOnlyMyProjectsNewestFirstWithPagination() throws Exception {
        createdId(owner, "First");
        createdId(owner, "Second");
        createdId(owner, "Third");
        createdId(otherUser, "Not mine");

        mockMvc.perform(get("/api/v1/projects").param("size", "2").header("Authorization", owner.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].name").value("Third"))
                .andExpect(jsonPath("$.content[1].name").value("Second"))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));

        mockMvc.perform(get("/api/v1/projects").param("size", "2").param("page", "1")
                        .header("Authorization", owner.bearer()))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].name").value("First"));
    }

    @Test
    void listCanBeSortedByNameButNotByPrivateFields() throws Exception {
        createdId(owner, "Beta");
        createdId(owner, "Alpha");

        mockMvc.perform(get("/api/v1/projects").param("sort", "name,asc").header("Authorization", owner.bearer()))
                .andExpect(jsonPath("$.content[0].name").value("Alpha"));
        mockMvc.perform(get("/api/v1/projects").param("sort", "owner.passwordHash")
                        .header("Authorization", owner.bearer()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Cannot sort by 'owner.passwordHash'")));
    }

    @Test
    void pageSizeIsCappedAt100() throws Exception {
        mockMvc.perform(get("/api/v1/projects").param("size", "5000").header("Authorization", owner.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(100));
    }

    // ---------- get / update / delete ----------

    @Test
    void ownerCanGetUpdateAndDeleteTheirProject() throws Exception {
        long id = createdId(owner, "Original");

        mockMvc.perform(get("/api/v1/projects/" + id).header("Authorization", owner.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Original"));

        mockMvc.perform(put("/api/v1/projects/" + id).header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(body("Renamed", 8.40, 76.80, 8.60, 77.10)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Renamed"))
                .andExpect(jsonPath("$.maxLng").value(77.10));

        mockMvc.perform(delete("/api/v1/projects/" + id).header("Authorization", owner.bearer()))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/projects/" + id).header("Authorization", owner.bearer()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Project " + id + " not found"));
    }

    @Test
    void otherUserGets403ForGetUpdateAndDelete() throws Exception {
        long id = createdId(owner, "Private plan");

        mockMvc.perform(get("/api/v1/projects/" + id).header("Authorization", otherUser.bearer()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.message").value("You do not have access to this project"));
        mockMvc.perform(put("/api/v1/projects/" + id).header("Authorization", otherUser.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(body("Hijacked", 8.45, 76.88, 8.58, 77.02)))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/projects/" + id).header("Authorization", otherUser.bearer()))
                .andExpect(status().isForbidden());

        // Nothing changed for the owner
        mockMvc.perform(get("/api/v1/projects/" + id).header("Authorization", owner.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Private plan"));
    }

    @Test
    void unknownProjectReturns404AndNonNumericIdReturns400() throws Exception {
        mockMvc.perform(get("/api/v1/projects/999999999").header("Authorization", owner.bearer()))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/projects/abc").header("Authorization", owner.bearer()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid value 'abc' for parameter 'id'"));
    }
}
