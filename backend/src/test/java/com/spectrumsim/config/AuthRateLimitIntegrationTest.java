package com.spectrumsim.config;

import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.spectrumsim.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Rate limiting of the auth endpoints with a small limit of 3 requests per IP and endpoint. */
@SpringBootTest(properties = {
        "app.rate-limit.auth.capacity=3",
        "app.rate-limit.auth.refill-period=1h",
        "app.cors.allowed-origins=http://localhost:5173"
})
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AuthRateLimitIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    /** Each test uses its own fake client IP, so the tests do not share buckets. */
    private static MockHttpServletRequestBuilder loginFrom(String ip) {
        return post("/api/v1/auth/login")
                .with(request -> {
                    request.setRemoteAddr(ip);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": \"nobody@example.com\", \"password\": \"Wrong12345\"}");
    }

    @Test
    void fourthLoginAttemptFromSameIpGets429WithRetryAfter() throws Exception {
        for (int i = 0; i < 3; i++) {
            mockMvc.perform(loginFrom("10.0.0.1")).andExpect(status().isUnauthorized());
        }

        mockMvc.perform(loginFrom("10.0.0.1"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.timestamp", notNullValue()))
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.error").value("Too Many Requests"))
                .andExpect(jsonPath("$.message").value(AuthRateLimitFilter.TOO_MANY_REQUESTS_MESSAGE))
                .andExpect(jsonPath("$.path").value("/api/v1/auth/login"));
    }

    @Test
    void otherIpsAndOtherEndpointsKeepTheirOwnLimit() throws Exception {
        for (int i = 0; i < 4; i++) {
            mockMvc.perform(loginFrom("10.0.0.2"));
        }
        mockMvc.perform(loginFrom("10.0.0.2")).andExpect(status().isTooManyRequests());

        // Another client is not affected
        mockMvc.perform(loginFrom("10.0.0.3")).andExpect(status().isUnauthorized());
        // Same client, different endpoint: refresh has its own budget (400 = reached the controller)
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .with(request -> {
                            request.setRemoteAddr("10.0.0.2");
                            return request;
                        })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void nonAuthEndpointsAreNotLimited() throws Exception {
        for (int i = 0; i < 10; i++) {
            mockMvc.perform(get("/api/v1/health")).andExpect(status().isOk());
        }
    }

    @Test
    void rateLimitResponseKeepsCorsHeadersSoBrowsersCanReadIt() throws Exception {
        for (int i = 0; i < 3; i++) {
            mockMvc.perform(loginFrom("10.0.0.4").header("Origin", "http://localhost:5173"));
        }

        mockMvc.perform(loginFrom("10.0.0.4").header("Origin", "http://localhost:5173"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
    }
}
