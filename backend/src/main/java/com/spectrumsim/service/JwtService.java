package com.spectrumsim.service;

import com.spectrumsim.config.JwtProperties;
import com.spectrumsim.dto.AuthenticatedUser;
import com.spectrumsim.entity.Role;
import com.spectrumsim.exception.InvalidTokenException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Service;

/**
 * Creates and validates JSON Web Tokens (JWT), signed with HMAC-SHA256.
 * <ul>
 *   <li><b>Access token</b> (15 min): sent with every API call in {@code Authorization: Bearer ...}.</li>
 *   <li><b>Refresh token</b> (7 days): only used to get a new access token when the old one expires.</li>
 * </ul>
 * Each token carries a {@code type} claim, so a refresh token can never be used as an access token
 * (or the other way around).
 */
@Service
public class JwtService {

    static final String CLAIM_EMAIL = "email";
    static final String CLAIM_ROLE = "role";
    static final String CLAIM_TYPE = "type";

    /** Which kind of token this is; stored in the {@code type} claim. */
    public enum TokenType { ACCESS, REFRESH }

    /** Verified contents of a token. */
    public record TokenClaims(Long userId, String email, Role role, TokenType type, String tokenId,
                              Instant expiresAt) {

        public AuthenticatedUser toAuthenticatedUser() {
            return new AuthenticatedUser(userId, email, role);
        }
    }

    private final JwtProperties properties;
    private final Clock clock;
    private final SecretKey signingKey;

    public JwtService(JwtProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
        this.signingKey = Keys.hmacShaKeyFor(properties.secret().getBytes(StandardCharsets.UTF_8));
    }

    public String generateAccessToken(AuthenticatedUser user) {
        return generate(user, TokenType.ACCESS, properties.accessTokenTtl());
    }

    public String generateRefreshToken(AuthenticatedUser user) {
        return generate(user, TokenType.REFRESH, properties.refreshTokenTtl());
    }

    /** Validates a token from the Authorization header. Throws {@link InvalidTokenException} if it is not usable. */
    public TokenClaims parseAccessToken(String token) {
        return parse(token, TokenType.ACCESS);
    }

    /** Validates a token sent to the refresh endpoint. Throws {@link InvalidTokenException} if it is not usable. */
    public TokenClaims parseRefreshToken(String token) {
        return parse(token, TokenType.REFRESH);
    }

    public Duration accessTokenTtl() {
        return properties.accessTokenTtl();
    }

    public Duration refreshTokenTtl() {
        return properties.refreshTokenTtl();
    }

    private String generate(AuthenticatedUser user, TokenType type, Duration ttl) {
        Instant now = clock.instant();
        return Jwts.builder()
                .issuer(properties.issuer())
                .subject(String.valueOf(user.id()))
                .claim(CLAIM_EMAIL, user.email())
                .claim(CLAIM_ROLE, user.role().name())
                .claim(CLAIM_TYPE, type.name())
                .id(UUID.randomUUID().toString()) // unique per token ("jti"), useful for revocation later
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(ttl)))
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();
    }

    private TokenClaims parse(String token, TokenType expectedType) {
        if (token == null || token.isBlank()) {
            throw new InvalidTokenException("Token is missing");
        }
        Claims claims;
        try {
            // Verifies the signature, the issuer and the expiry time (using our clock)
            claims = Jwts.parser()
                    .verifyWith(signingKey)
                    .requireIssuer(properties.issuer())
                    .clock(() -> Date.from(clock.instant()))
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (JwtException | IllegalArgumentException ex) {
            throw new InvalidTokenException("Invalid token: " + ex.getMessage(), ex);
        }

        TokenType actualType = readEnum(TokenType.class, claims.get(CLAIM_TYPE, String.class), CLAIM_TYPE);
        if (actualType != expectedType) {
            throw new InvalidTokenException("Expected " + expectedType + " token but got " + actualType);
        }
        return new TokenClaims(
                readUserId(claims.getSubject()),
                requireText(claims.get(CLAIM_EMAIL, String.class), CLAIM_EMAIL),
                readEnum(Role.class, claims.get(CLAIM_ROLE, String.class), CLAIM_ROLE),
                actualType,
                claims.getId(),
                claims.getExpiration().toInstant());
    }

    private static Long readUserId(String subject) {
        try {
            return Long.valueOf(requireText(subject, "sub"));
        } catch (NumberFormatException ex) {
            throw new InvalidTokenException("Token subject is not a user id", ex);
        }
    }

    private static <E extends Enum<E>> E readEnum(Class<E> type, String value, String claimName) {
        try {
            return Enum.valueOf(type, requireText(value, claimName));
        } catch (IllegalArgumentException ex) {
            throw new InvalidTokenException("Token claim '" + claimName + "' has an unknown value", ex);
        }
    }

    private static String requireText(String value, String claimName) {
        if (value == null || value.isBlank()) {
            throw new InvalidTokenException("Token claim '" + claimName + "' is missing");
        }
        return value;
    }
}
