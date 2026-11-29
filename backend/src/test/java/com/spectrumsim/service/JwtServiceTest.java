package com.spectrumsim.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.spectrumsim.config.JwtProperties;
import com.spectrumsim.dto.AuthenticatedUser;
import com.spectrumsim.entity.Role;
import com.spectrumsim.exception.InvalidTokenException;
import com.spectrumsim.service.JwtService.TokenClaims;
import com.spectrumsim.service.JwtService.TokenType;
import com.spectrumsim.support.MutableClock;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Plain unit tests: no Spring context, a controllable clock. */
class JwtServiceTest {

    private static final String SECRET = "unit-test-secret-that-is-long-enough-for-hs256!!";
    private static final Instant START = Instant.parse("2026-01-15T10:00:00Z");
    private static final AuthenticatedUser USER = new AuthenticatedUser(42L, "asha@example.com", Role.USER);

    private MutableClock clock;
    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(START);
        jwtService = new JwtService(properties(SECRET, "spectrumsim"), clock);
    }

    private static JwtProperties properties(String secret, String issuer) {
        return new JwtProperties(secret, issuer, Duration.ofMinutes(15), Duration.ofDays(7));
    }

    @Nested
    class AccessTokens {

        @Test
        void roundTripKeepsUserDetails() {
            String token = jwtService.generateAccessToken(USER);

            TokenClaims claims = jwtService.parseAccessToken(token);

            assertThat(claims.userId()).isEqualTo(42L);
            assertThat(claims.email()).isEqualTo("asha@example.com");
            assertThat(claims.role()).isEqualTo(Role.USER);
            assertThat(claims.type()).isEqualTo(TokenType.ACCESS);
            assertThat(claims.toAuthenticatedUser()).isEqualTo(USER);
        }

        @Test
        void expiresAfter15Minutes() {
            String token = jwtService.generateAccessToken(USER);

            assertThat(jwtService.parseAccessToken(token).expiresAt()).isEqualTo(START.plus(Duration.ofMinutes(15)));

            clock.advance(Duration.ofMinutes(14));
            assertThat(jwtService.parseAccessToken(token).userId()).isEqualTo(42L);

            clock.advance(Duration.ofMinutes(1).plusSeconds(1));
            assertThatThrownBy(() -> jwtService.parseAccessToken(token))
                    .isInstanceOf(InvalidTokenException.class)
                    .hasMessageContaining("expired");
        }

        @Test
        void cannotBeUsedAsRefreshToken() {
            String accessToken = jwtService.generateAccessToken(USER);

            assertThatThrownBy(() -> jwtService.parseRefreshToken(accessToken))
                    .isInstanceOf(InvalidTokenException.class)
                    .hasMessageContaining("Expected REFRESH token");
        }

        @Test
        void keepsAdminRole() {
            AuthenticatedUser admin = new AuthenticatedUser(1L, "admin@example.com", Role.ADMIN);

            assertThat(jwtService.parseAccessToken(jwtService.generateAccessToken(admin)).role())
                    .isEqualTo(Role.ADMIN);
        }
    }

    @Nested
    class RefreshTokens {

        @Test
        void roundTripKeepsUserDetails() {
            TokenClaims claims = jwtService.parseRefreshToken(jwtService.generateRefreshToken(USER));

            assertThat(claims.toAuthenticatedUser()).isEqualTo(USER);
            assertThat(claims.type()).isEqualTo(TokenType.REFRESH);
            assertThat(claims.tokenId()).isNotBlank();
        }

        @Test
        void expiresAfter7Days() {
            String token = jwtService.generateRefreshToken(USER);

            clock.advance(Duration.ofDays(6).plusHours(23));
            assertThat(jwtService.parseRefreshToken(token).userId()).isEqualTo(42L);

            clock.advance(Duration.ofHours(1).plusSeconds(1));
            assertThatThrownBy(() -> jwtService.parseRefreshToken(token)).isInstanceOf(InvalidTokenException.class);
        }

        @Test
        void cannotBeUsedAsAccessToken() {
            String refreshToken = jwtService.generateRefreshToken(USER);

            assertThatThrownBy(() -> jwtService.parseAccessToken(refreshToken))
                    .isInstanceOf(InvalidTokenException.class)
                    .hasMessageContaining("Expected ACCESS token");
        }

        @Test
        void everyTokenHasAUniqueId() {
            // Same user, same instant: the token id ("jti") must still differ
            String first = jwtService.generateRefreshToken(USER);
            String second = jwtService.generateRefreshToken(USER);

            assertThat(first).isNotEqualTo(second);
            assertThat(jwtService.parseRefreshToken(first).tokenId())
                    .isNotEqualTo(jwtService.parseRefreshToken(second).tokenId());
        }
    }

    @Nested
    class RejectedTokens {

        @Test
        void tamperedPayloadIsRejected() {
            String token = jwtService.generateAccessToken(USER);
            String[] parts = token.split("\\.");
            // Swap in the payload of an ADMIN token while keeping the original signature
            String adminPayload = jwtService.generateAccessToken(new AuthenticatedUser(42L, "asha@example.com",
                    Role.ADMIN)).split("\\.")[1];
            String forged = parts[0] + "." + adminPayload + "." + parts[2];

            assertThatThrownBy(() -> jwtService.parseAccessToken(forged)).isInstanceOf(InvalidTokenException.class);
        }

        @Test
        void tokenSignedWithAnotherSecretIsRejected() {
            JwtService otherServer = new JwtService(
                    properties("a-completely-different-secret-also-long-enough!!", "spectrumsim"), clock);

            String foreignToken = otherServer.generateAccessToken(USER);

            assertThatThrownBy(() -> jwtService.parseAccessToken(foreignToken))
                    .isInstanceOf(InvalidTokenException.class);
        }

        @Test
        void tokenFromAnotherIssuerIsRejected() {
            JwtService otherIssuer = new JwtService(properties(SECRET, "someone-else"), clock);

            String token = otherIssuer.generateAccessToken(USER);

            assertThatThrownBy(() -> jwtService.parseAccessToken(token)).isInstanceOf(InvalidTokenException.class);
        }

        @Test
        void garbageAndEmptyValuesAreRejected() {
            assertThatThrownBy(() -> jwtService.parseAccessToken("not-a-jwt")).isInstanceOf(InvalidTokenException.class);
            assertThatThrownBy(() -> jwtService.parseAccessToken("a.b.c")).isInstanceOf(InvalidTokenException.class);
            assertThatThrownBy(() -> jwtService.parseAccessToken("")).isInstanceOf(InvalidTokenException.class);
            assertThatThrownBy(() -> jwtService.parseAccessToken(null)).isInstanceOf(InvalidTokenException.class);
        }
    }

    @Nested
    class Configuration {

        @Test
        void secretShorterThan32BytesIsRefused() {
            assertThatThrownBy(() -> properties("too-short-secret", "spectrumsim"))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("at least 32 bytes");
        }

        @Test
        void missingSecretIsRefused() {
            assertThatThrownBy(() -> properties(null, "spectrumsim")).isInstanceOf(IllegalStateException.class);
        }

        @Test
        void nonPositiveLifetimeIsRefused() {
            assertThatThrownBy(() -> new JwtProperties(SECRET, "spectrumsim", Duration.ZERO, Duration.ofDays(7)))
                    .isInstanceOf(IllegalStateException.class);
        }

        @Test
        void secretIsNeverPrintedByToString() {
            assertThat(properties(SECRET, "spectrumsim").toString()).doesNotContain(SECRET);
        }
    }
}
