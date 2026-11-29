package com.spectrumsim.dto;

import jakarta.validation.constraints.NotBlank;

/** Body of {@code POST /api/v1/auth/refresh}. */
public record RefreshRequest(@NotBlank String refreshToken) {

    @Override
    public String toString() {
        return "RefreshRequest{refreshToken=***}";
    }
}
