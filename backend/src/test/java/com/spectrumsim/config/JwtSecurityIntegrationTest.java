package com.spectrumsim.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.spectrumsim.TestcontainersConfiguration;
import com.spectrumsim.dto.AuthenticatedUser;
import com.spectrumsim.entity.Role;
import com.spectrumsim.service.JwtService;
import java.time.Clock;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The full security chain with a real application context: JWT filter, public vs. protected endpoints,
 * role checks and the 401/403 error JSON.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, JwtSecurityIntegrationTest.WhoAmIController.class})
class JwtSecurityIntegrationTest {

    private static final AuthenticatedUser USER = new AuthenticatedUser(7L, "asha@example.com", Role.USER);
    private static final AuthenticatedUser ADMIN = new AuthenticatedUser(1L, "admin@example.com", Role.ADMIN);

    /** Test-only protected endpoint that echoes the logged-in user. */
    @RestController
    static class WhoAmIController {
        @GetMapping("/api/v1/test/whoami")
        AuthenticatedUser whoAmI(@AuthenticationPrincipal AuthenticatedUser user) {
            return user;
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private JwtProperties jwtProperties;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void protectedEndpointWithoutTokenReturns401Json() throws Exception {
        mockMvc.perform(get("/api/v1/test/whoami"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(jsonPath("$.timestamp", notNullValue()))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.message").value(SecurityErrorHandlers.UNAUTHORIZED_MESSAGE))
                .andExpect(jsonPath("$.path").value("/api/v1/test/whoami"));
    }

    @Test
    void validAccessTokenAuthenticatesTheUser() throws Exception {
        mockMvc.perform(get("/api/v1/test/whoami").header("Authorization", bearer(jwtService.generateAccessToken(USER))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.email").value("asha@example.com"))
                .andExpect(jsonPath("$.role").value("USER"));
    }

    @Test
    void refreshTokenCannotBeUsedToCallTheApi() throws Exception {
        mockMvc.perform(get("/api/v1/test/whoami").header("Authorization", bearer(jwtService.generateRefreshToken(USER))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void expiredAccessTokenIsRejected() throws Exception {
        // Issued 16 minutes ago with a 15-minute lifetime
        Clock past = Clock.offset(Clock.systemUTC(), Duration.ofMinutes(-16));
        String expired = new JwtService(jwtProperties, past).generateAccessToken(USER);

        mockMvc.perform(get("/api/v1/test/whoami").header("Authorization", bearer(expired)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void malformedOrNonBearerHeadersAreRejected() throws Exception {
        mockMvc.perform(get("/api/v1/test/whoami").header("Authorization", "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/test/whoami").header("Authorization", "Basic YWRtaW46YWRtaW4="))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void publicEndpointStillWorksWithAnInvalidToken() throws Exception {
        mockMvc.perform(get("/api/v1/health").header("Authorization", "Bearer garbage"))
                .andExpect(status().isOk());
    }

    @Test
    void unknownEndpointReturns401WhenAnonymousAnd404WhenAuthenticated() throws Exception {
        // Anonymous callers must not learn which URLs exist
        mockMvc.perform(get("/api/v1/does-not-exist"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/does-not-exist").header("Authorization", bearer(jwtService.generateAccessToken(USER))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void actuatorMetricsAreForAdminsOnly() throws Exception {
        mockMvc.perform(get("/actuator/metrics"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/actuator/metrics").header("Authorization", bearer(jwtService.generateAccessToken(USER))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.message").value(SecurityErrorHandlers.FORBIDDEN_MESSAGE));
        mockMvc.perform(get("/actuator/metrics").header("Authorization", bearer(jwtService.generateAccessToken(ADMIN))))
                .andExpect(status().isOk());
    }

    @Test
    void passwordEncoderIsBcrypt() {
        String hash = passwordEncoder.encode("S3cret-pass");

        assertThat(hash).startsWith("$2a$").hasSize(60);
        assertThat(passwordEncoder.matches("S3cret-pass", hash)).isTrue();
        assertThat(passwordEncoder.matches("wrong", hash)).isFalse();
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }
}
