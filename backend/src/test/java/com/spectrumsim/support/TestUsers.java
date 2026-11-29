package com.spectrumsim.support;

import com.spectrumsim.dto.AuthenticatedUser;
import com.spectrumsim.entity.Role;
import com.spectrumsim.entity.User;
import com.spectrumsim.repository.UserRepository;
import com.spectrumsim.service.JwtService;
import java.util.UUID;

/**
 * Creates users directly in the database and signs an access token for them, so integration tests do not
 * depend on the (rate-limited) login endpoint. Each user gets a unique email, keeping tests independent.
 */
public class TestUsers {

    /** A real BCrypt hash; tests never log in with a password, so its value does not matter. */
    private static final String PASSWORD_HASH = "$2a$10$7EqJtq98hPqEX7fNZaFWoOhi5BWX4Z1yAqVdUfMsNyRUYD2JkX9wS";

    /** A created user plus a ready-to-use {@code Authorization} header value. */
    public record TestUser(Long id, String email, String bearer) {
    }

    private final UserRepository userRepository;
    private final JwtService jwtService;

    public TestUsers(UserRepository userRepository, JwtService jwtService) {
        this.userRepository = userRepository;
        this.jwtService = jwtService;
    }

    public TestUser create(String name) {
        String email = name.toLowerCase().replace(' ', '.') + "-" + UUID.randomUUID() + "@example.com";
        User user = userRepository.saveAndFlush(new User(name, email, PASSWORD_HASH, Role.USER));
        String token = jwtService.generateAccessToken(AuthenticatedUser.from(user));
        return new TestUser(user.getId(), user.getEmail(), "Bearer " + token);
    }
}
