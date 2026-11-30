package com.spectrumsim.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.spectrumsim.TestcontainersConfiguration;
import com.spectrumsim.repository.UserRepository;
import com.spectrumsim.service.JwtService;
import com.spectrumsim.service.coverage.CoverageCalculator;
import com.spectrumsim.support.TestUsers;
import com.spectrumsim.support.TestUsers.TestUser;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Coverage API with the real engine, cache and PostgreSQL.
 * Project area: lat 8.47-8.53, lng 76.92-76.98 (≈ 6.7 × 6.6 km → 34 × 33 cells of 200 m).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ExtendWith(OutputCaptureExtension.class)
class CoverageControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private JwtService jwtService;
    @Autowired
    private CoverageCalculator coverageCalculator;

    private TestUser owner;
    private TestUser otherUser;
    private long projectId;
    private String coverageUrl;
    private String towersUrl;

    @BeforeEach
    void createProject() throws Exception {
        TestUsers users = new TestUsers(userRepository, jwtService);
        owner = users.create("Owner");
        otherUser = users.create("Other");
        String json = mockMvc.perform(post("/api/v1/projects").header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Coverage", "minLat": 8.47, "minLng": 76.92, "maxLat": 8.53, "maxLng": 76.98}"""))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        projectId = ((Number) JsonPath.read(json, "$.id")).longValue();
        coverageUrl = "/api/v1/projects/" + projectId + "/coverage";
        towersUrl = "/api/v1/projects/" + projectId + "/towers";
    }

    private long addTower(String name, double lat, double lng, String type) throws Exception {
        String json = mockMvc.perform(post(towersUrl).header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "%s", "latitude": %s, "longitude": %s, "type": "%s"}"""
                                .formatted(name, lat, lng, type)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }

    private ResultActions getCoverage(TestUser user) throws Exception {
        return mockMvc.perform(get(coverageUrl).header("Authorization", user.bearer()));
    }

    private double coveragePercent() throws Exception {
        String json = getCoverage(owner).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.summary.coveragePercent")).doubleValue();
    }

    private static int count(String text, String part) {
        return text.split(Pattern.quote(part), -1).length - 1;
    }

    @Test
    void emptyProjectIsOneBigDeadZone() throws Exception {
        getCoverage(owner)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId").value(projectId))
                .andExpect(jsonPath("$.summary.towerCount").value(0))
                .andExpect(jsonPath("$.summary.towersByType.FIVE_G_MMWAVE").value(0))
                .andExpect(jsonPath("$.summary.towersByType.FIVE_G_MIDBAND").value(0))
                .andExpect(jsonPath("$.summary.towersByType.FOUR_G_LTE").value(0))
                .andExpect(jsonPath("$.summary.totalCost").value(0))
                .andExpect(jsonPath("$.summary.coveragePercent").value(0.0))
                .andExpect(jsonPath("$.summary.rows").value(34))
                .andExpect(jsonPath("$.summary.columns").value(33))
                .andExpect(jsonPath("$.summary.totalCells").value(34 * 33))
                .andExpect(jsonPath("$.summary.deadZoneCells").value(34 * 33))
                .andExpect(jsonPath("$.cells", hasSize(34 * 33)))
                .andExpect(jsonPath("$.cells[0].level").value("NONE"));
    }

    @Test
    void returnsSummaryAndCellsForTheProjectsTowers() throws Exception {
        addTower("Centre", 8.50, 76.95, "FIVE_G_MIDBAND");
        addTower("North", 8.52, 76.94, "FOUR_G_LTE");

        getCoverage(owner)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.towerCount").value(2))
                .andExpect(jsonPath("$.summary.towersByType.FIVE_G_MMWAVE").value(0))
                .andExpect(jsonPath("$.summary.towersByType.FIVE_G_MIDBAND").value(1))
                .andExpect(jsonPath("$.summary.towersByType.FOUR_G_LTE").value(1))
                .andExpect(jsonPath("$.summary.totalCost").value(6000000.0))
                .andExpect(jsonPath("$.summary.coveragePercent", greaterThan(50.0)))
                .andExpect(jsonPath("$.summary.strongCells", greaterThan(0)))
                .andExpect(jsonPath("$.summary.weakCells", greaterThan(0)))
                .andExpect(jsonPath("$.summary.cellSizeMeters").value(200.0))
                .andExpect(jsonPath("$.summary.calculationTimeMs", notNullValue()))
                .andExpect(jsonPath("$.summary.calculatedAt", notNullValue()))
                .andExpect(jsonPath("$.summary.strongThresholdDbm").value(-85.0))
                .andExpect(jsonPath("$.summary.weakThresholdDbm").value(-100.0))
                .andExpect(jsonPath("$.cells[0].latitude", notNullValue()))
                .andExpect(jsonPath("$.cells[0].longitude", notNullValue()));
    }

    @Test
    void secondCallIsServedFromTheCache(CapturedOutput output) throws Exception {
        addTower("Centre", 8.50, 76.95, "FIVE_G_MIDBAND");
        String miss = "Coverage cache miss for project id=" + projectId;
        String hit = "Coverage cache hit for project id=" + projectId;

        String first = getCoverage(owner).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(count(output.getOut(), miss)).isEqualTo(1);
        assertThat(count(output.getOut(), hit)).isZero();

        String second = getCoverage(owner).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(count(output.getOut(), hit)).isEqualTo(1);
        assertThat(count(output.getOut(), miss)).as("not calculated again").isEqualTo(1);
        // Same calculation, same timestamp
        assertThat(second).isEqualTo(first);
    }

    @Test
    void addingMovingAndDeletingTowersInvalidatesTheCache(CapturedOutput output) throws Exception {
        String miss = "Coverage cache miss for project id=" + projectId;
        double empty = coveragePercent();

        long towerId = addTower("Centre", 8.50, 76.95, "FIVE_G_MIDBAND");
        double withTower = coveragePercent();
        assertThat(withTower).isGreaterThan(empty);

        // Move the tower into the corner: less of its circle lies inside the area
        mockMvc.perform(put(towersUrl + "/" + towerId).header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Centre", "latitude": 8.471, "longitude": 76.921, "type": "FIVE_G_MIDBAND"}"""))
                .andExpect(status().isOk());
        double moved = coveragePercent();
        assertThat(moved).isLessThan(withTower);

        mockMvc.perform(delete(towersUrl + "/" + towerId).header("Authorization", owner.bearer()))
                .andExpect(status().isNoContent());
        assertThat(coveragePercent()).isEqualTo(empty);

        // Every change caused exactly one new calculation
        assertThat(count(output.getOut(), miss)).isEqualTo(4);
    }

    @Test
    void changingTheProjectAreaInvalidatesTheCache() throws Exception {
        getCoverage(owner).andExpect(jsonPath("$.summary.rows").value(34));

        mockMvc.perform(put("/api/v1/projects/" + projectId).header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Coverage", "minLat": 8.47, "minLng": 76.92, "maxLat": 8.50, "maxLng": 76.98}"""))
                .andExpect(status().isOk());

        getCoverage(owner).andExpect(jsonPath("$.summary.rows").value(17));
    }

    @Test
    void failedChangesKeepTheCachedResult(CapturedOutput output) throws Exception {
        getCoverage(owner).andExpect(status().isOk());

        // Rejected: outside the project area
        mockMvc.perform(post(towersUrl).header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Far", "latitude": 9.5, "longitude": 76.95, "type": "FOUR_G_LTE"}"""))
                .andExpect(status().isBadRequest());

        getCoverage(owner).andExpect(status().isOk());
        assertThat(count(output.getOut(), "Coverage cache hit for project id=" + projectId)).isEqualTo(1);
    }

    @Test
    void concurrentRequestsForAnUncachedProjectCalculateOnlyOnce(CapturedOutput output) throws Exception {
        for (int i = 0; i < 10; i++) {
            addTower("T" + i, 8.475 + i * 0.005, 76.925 + i * 0.005, "FOUR_G_LTE");
        }
        int threads = 16;
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Object>> results = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(threads)) {
            for (int i = 0; i < threads; i++) {
                results.add(pool.submit(() -> {
                    start.await(); // all threads ask at the same moment
                    return coverageCalculator.calculate(projectId);
                }));
            }
            start.countDown();
            for (Future<Object> result : results) {
                assertThat(result.get()).isNotNull();
            }
        }

        // Without sync=true every waiting thread would compute the same grid itself (a "cache stampede")
        assertThat(count(output.getOut(), "Coverage cache miss for project id=" + projectId)).isEqualTo(1);
    }

    @Test
    void otherUserGets403EvenWhenTheResultIsCached() throws Exception {
        getCoverage(owner).andExpect(status().isOk()); // now cached

        getCoverage(otherUser)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("You do not have access to this project"));
    }

    @Test
    void unknownProjectAndMissingTokenAreRejected() throws Exception {
        mockMvc.perform(get("/api/v1/projects/999999999/coverage").header("Authorization", owner.bearer()))
                .andExpect(status().isNotFound());
        mockMvc.perform(get(coverageUrl)).andExpect(status().isUnauthorized());
    }
}
