package com.spectrumsim.dto;

import com.spectrumsim.entity.Role;
import com.spectrumsim.entity.User;

/**
 * The logged-in user for the current request, built from a verified access token.
 * Controllers can receive it with {@code @AuthenticationPrincipal AuthenticatedUser user}.
 */
public record AuthenticatedUser(Long id, String email, Role role) {

    public static AuthenticatedUser from(User user) {
        return new AuthenticatedUser(user.getId(), user.getEmail(), user.getRole());
    }
}
