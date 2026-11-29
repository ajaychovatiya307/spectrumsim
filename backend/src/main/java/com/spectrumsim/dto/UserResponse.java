package com.spectrumsim.dto;

import com.spectrumsim.entity.Role;
import java.time.Instant;

/** Public view of a user. Never contains the password hash. */
public record UserResponse(Long id, String name, String email, Role role, Instant createdAt) {
}
