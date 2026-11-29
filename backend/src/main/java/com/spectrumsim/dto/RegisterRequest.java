package com.spectrumsim.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.nio.charset.StandardCharsets;

/** Body of {@code POST /api/v1/auth/register}. */
public record RegisterRequest(

        @Schema(example = "Asha Nair")
        @NotBlank @Size(max = 100)
        String name,

        @Schema(example = "asha@example.com")
        @NotBlank @Email @Size(max = 255)
        String email,

        @Schema(example = "Planner2026", description = "8-72 characters, at least one letter and one digit")
        @NotBlank
        @Size(min = 8, max = 72)
        @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$", message = "must contain at least one letter and one digit")
        String password) {

    /**
     * BCrypt only uses the first 72 BYTES of a password. Characters outside ASCII take several bytes,
     * so the character-count check above is not enough on its own.
     */
    @Schema(hidden = true)
    @AssertTrue(message = "password must be at most 72 bytes")
    public boolean isPasswordWithinBcryptLimit() {
        return password == null || password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }

    /** Never print the password, e.g. in logs. */
    @Override
    public String toString() {
        return "RegisterRequest{name='" + name + "', email='" + email + "', password=***}";
    }
}
