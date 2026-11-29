package com.spectrumsim.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Body of {@code POST /api/v1/auth/login}.
 * Only basic checks here: password rules are not revealed at login.
 */
public record LoginRequest(

        @Schema(example = "asha@example.com")
        @NotBlank @Email @Size(max = 255)
        String email,

        @Schema(example = "Planner2026")
        @NotBlank @Size(max = 200)
        String password) {

    @Override
    public String toString() {
        return "LoginRequest{email='" + email + "', password=***}";
    }
}
