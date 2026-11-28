package com.spectrumsim.config;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * JWT settings from {@code app.jwt.*} in application.yml.
 *
 * @param secret          HMAC signing key, from env {@code JWT_SECRET}; at least 32 bytes (256 bits) for HS256
 * @param issuer          value of the {@code iss} claim; tokens from any other issuer are rejected
 * @param accessTokenTtl  lifetime of access tokens (short: limits damage if one leaks)
 * @param refreshTokenTtl lifetime of refresh tokens (long: user stays logged in)
 */
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(String secret, String issuer, Duration accessTokenTtl, Duration refreshTokenTtl) {

    /** HS256 needs a key of at least 256 bits; shorter keys can be brute-forced. */
    static final int MIN_SECRET_BYTES = 32;

    public JwtProperties {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("app.jwt.secret (JWT_SECRET) must be at least " + MIN_SECRET_BYTES
                    + " bytes. Generate one with: openssl rand -base64 48");
        }
        if (issuer == null || issuer.isBlank()) {
            throw new IllegalStateException("app.jwt.issuer must not be blank");
        }
        requirePositive(accessTokenTtl, "app.jwt.access-token-ttl");
        requirePositive(refreshTokenTtl, "app.jwt.refresh-token-ttl");
    }

    private static void requirePositive(Duration duration, String name) {
        if (duration == null || duration.isZero() || duration.isNegative()) {
            throw new IllegalStateException(name + " must be a positive duration");
        }
    }

    /** Hides the secret if this object is ever logged. */
    @Override
    public String toString() {
        return "JwtProperties{issuer='" + issuer + "', accessTokenTtl=" + accessTokenTtl
                + ", refreshTokenTtl=" + refreshTokenTtl + ", secret=***}";
    }
}
