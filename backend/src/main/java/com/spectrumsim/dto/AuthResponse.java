package com.spectrumsim.dto;

/**
 * Returned by register, login and refresh.
 *
 * @param accessToken  short-lived token for the {@code Authorization: Bearer ...} header
 * @param refreshToken long-lived token, only for {@code POST /api/v1/auth/refresh}
 * @param tokenType    always "Bearer"
 * @param expiresIn    access token lifetime in seconds
 * @param user         the authenticated user
 */
public record AuthResponse(String accessToken, String refreshToken, String tokenType, long expiresIn,
                           UserResponse user) {

    public static final String BEARER = "Bearer";

    @Override
    public String toString() {
        return "AuthResponse{tokenType='" + tokenType + "', expiresIn=" + expiresIn + ", user=" + user
                + ", tokens=***}";
    }
}
