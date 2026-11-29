package com.spectrumsim.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.spectrumsim.TestcontainersConfiguration;
import com.spectrumsim.repository.UserRepository;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * All auth endpoints against the full application and a real PostgreSQL.
 * The rate limit is raised here so it does not interfere; it has its own test.
 * Every test uses a fresh random email, so tests do not depend on each other.
 */
@SpringBootTest(properties = "app.rate-limit.auth.capacity=1000")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AuthControllerIntegrationTest {

    private static final String PASSWORD = "Planner2026";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    private static String uniqueEmail() {
        return "user-" + UUID.randomUUID() + "@example.com";
    }

    private ResultActions register(String name, String email, String password) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name": "%s", "email": "%s", "password": "%s"}""".formatted(name, email, password)));
    }

    private ResultActions login(String email, String password) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "password": "%s"}""".formatted(email, password)));
    }

    private ResultActions refresh(String refreshToken) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"refreshToken": "%s"}""".formatted(refreshToken)));
    }

    private static String read(ResultActions result, String path) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), path);
    }

    // ---------- register ----------

    @Test
    void registerCreatesAccountAndReturnsTokens() throws Exception {
        String email = uniqueEmail();

        register("Asha Nair", email.toUpperCase(), PASSWORD)
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/auth/me"))
                .andExpect(jsonPath("$.accessToken", notNullValue()))
                .andExpect(jsonPath("$.refreshToken", notNullValue()))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(900))
                .andExpect(jsonPath("$.user.id", notNullValue()))
                .andExpect(jsonPath("$.user.name").value("Asha Nair"))
                .andExpect(jsonPath("$.user.email").value(email)) // stored lowercase
                .andExpect(jsonPath("$.user.role").value("USER"))
                .andExpect(jsonPath("$.user.createdAt", notNullValue()))
                .andExpect(content().string(not(containsString("password"))));

        // Stored as a BCrypt hash, never as plain text
        assertThat(userRepository.findByEmail(email))
                .hasValueSatisfying(user -> assertThat(user.getPasswordHash())
                        .startsWith("$2a$").isNotEqualTo(PASSWORD));
    }

    @Test
    void registerWithExistingEmailInAnyCaseReturns409() throws Exception {
        String email = uniqueEmail();
        register("First", email, PASSWORD).andExpect(status().isCreated());

        register("Second", email.toUpperCase(), PASSWORD)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.message").value("An account with this email already exists"))
                .andExpect(jsonPath("$.path").value("/api/v1/auth/register"));
    }

    @Test
    void registerWithInvalidInputReturns400ListingEveryProblem() throws Exception {
        register("", "not-an-email", "short")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message", containsString("email: must be a well-formed email address")))
                .andExpect(jsonPath("$.message", containsString("name: must not be blank")))
                .andExpect(jsonPath("$.message", containsString("password: size must be between 8 and 72")));
    }

    @Test
    void registerRequiresLetterAndDigitInPassword() throws Exception {
        register("Asha", uniqueEmail(), "onlyletters")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("must contain at least one letter and one digit")));
    }

    @Test
    void registerRejectsPasswordOverBcrypt72ByteLimit() throws Exception {
        // 30 characters, but each "é" is 2 bytes in UTF-8 → 60 + 20 = 80 bytes
        String longInBytes = "é".repeat(30) + "a1".repeat(10);

        register("Asha", uniqueEmail(), longInBytes)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("password must be at most 72 bytes")));
    }

    @Test
    void registerWithMalformedJsonReturns400() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content("{oops"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Request body is missing or malformed"));
    }

    // ---------- login ----------

    @Test
    void loginWithCorrectPasswordReturnsTokens() throws Exception {
        String email = uniqueEmail();
        register("Asha", email, PASSWORD).andExpect(status().isCreated());

        login(email.toUpperCase(), PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken", notNullValue()))
                .andExpect(jsonPath("$.refreshToken", notNullValue()))
                .andExpect(jsonPath("$.user.email").value(email));
    }

    @Test
    void loginFailuresLookTheSameForWrongPasswordAndUnknownEmail() throws Exception {
        String email = uniqueEmail();
        register("Asha", email, PASSWORD).andExpect(status().isCreated());

        login(email, "WrongPass1")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password"));
        login(uniqueEmail(), PASSWORD)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password"));
    }

    @Test
    void loginWithMissingFieldsReturns400() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    // ---------- refresh ----------

    @Test
    void refreshReturnsNewTokensThatWork() throws Exception {
        String email = uniqueEmail();
        String refreshToken = read(register("Asha", email, PASSWORD), "$.refreshToken");

        ResultActions refreshed = refresh(refreshToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken", notNullValue()))
                .andExpect(jsonPath("$.refreshToken", notNullValue()))
                .andExpect(jsonPath("$.user.email").value(email));

        mockMvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + read(refreshed, "$.accessToken")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email));
    }

    @Test
    void refreshRejectsAccessTokensAndGarbage() throws Exception {
        String accessToken = read(register("Asha", uniqueEmail(), PASSWORD), "$.accessToken");

        refresh(accessToken)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid or expired token"));
        refresh("not-a-token").andExpect(status().isUnauthorized());
    }

    @Test
    void refreshWithoutTokenReturns400() throws Exception {
        mockMvc.perform(post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("refreshToken: must not be blank")));
    }

    // ---------- me ----------

    @Test
    void meReturnsTheLoggedInUser() throws Exception {
        String email = uniqueEmail();
        String accessToken = read(register("Ravi Kumar", email, PASSWORD), "$.accessToken");

        mockMvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Ravi Kumar"))
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(content().string(not(containsString("password"))));
    }

    @Test
    void meWithoutTokenReturns401() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void meWithRefreshTokenReturns401() throws Exception {
        String refreshToken = read(register("Asha", uniqueEmail(), PASSWORD), "$.refreshToken");

        mockMvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + refreshToken))
                .andExpect(status().isUnauthorized());
    }
}
