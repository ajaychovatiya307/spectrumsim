package com.spectrumsim.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.spectrumsim.dto.AuthResponse;
import com.spectrumsim.dto.AuthenticatedUser;
import com.spectrumsim.dto.LoginRequest;
import com.spectrumsim.dto.RegisterRequest;
import com.spectrumsim.dto.UserResponse;
import com.spectrumsim.entity.Role;
import com.spectrumsim.entity.User;
import com.spectrumsim.exception.EmailAlreadyExistsException;
import com.spectrumsim.exception.InvalidCredentialsException;
import com.spectrumsim.exception.InvalidTokenException;
import com.spectrumsim.mapper.UserMapper;
import com.spectrumsim.repository.UserRepository;
import com.spectrumsim.service.JwtService.TokenClaims;
import com.spectrumsim.service.JwtService.TokenType;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

/** Unit tests: repository, password encoder and JWT service are mocks; only AuthService logic is tested. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT) // shared stubs in setUp are not used by every test
class AuthServiceTest {

    private static final String DUMMY_HASH = "$2a$10$dummy";
    private static final String STORED_HASH = "$2a$10$stored";

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private JwtService jwtService;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        // The constructor hashes a random value for timing-safe logins
        when(passwordEncoder.encode(anyString())).thenReturn(DUMMY_HASH);
        when(jwtService.generateAccessToken(any())).thenReturn("access-token");
        when(jwtService.generateRefreshToken(any())).thenReturn("refresh-token");
        when(jwtService.accessTokenTtl()).thenReturn(Duration.ofMinutes(15));
        authService = new AuthService(userRepository, passwordEncoder, jwtService, new UserMapper());
    }

    /** Entities get their id from the database; tests set it directly. */
    private static User savedUser(long id, String email, Role role) {
        User user = new User("Asha", email, STORED_HASH, role);
        ReflectionTestUtils.setField(user, "id", id);
        ReflectionTestUtils.setField(user, "createdAt", Instant.parse("2026-01-01T00:00:00Z"));
        return user;
    }

    @Nested
    class Register {

        @Test
        void createsUserWithHashedPasswordNormalizedEmailAndUserRole() {
            when(userRepository.existsByEmail("asha@example.com")).thenReturn(false);
            when(passwordEncoder.encode("Planner2026")).thenReturn("$2a$10$hashed");
            when(userRepository.saveAndFlush(any(User.class))).thenAnswer(inv -> {
                User user = inv.getArgument(0);
                ReflectionTestUtils.setField(user, "id", 7L);
                return user;
            });

            AuthResponse response = authService.register(
                    new RegisterRequest("  Asha  ", "  Asha@Example.COM ", "Planner2026"));

            ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
            verify(userRepository).saveAndFlush(saved.capture());
            assertThat(saved.getValue().getEmail()).isEqualTo("asha@example.com");
            assertThat(saved.getValue().getName()).isEqualTo("Asha");
            assertThat(saved.getValue().getPasswordHash()).isEqualTo("$2a$10$hashed");
            assertThat(saved.getValue().getRole()).isEqualTo(Role.USER);

            assertThat(response.accessToken()).isEqualTo("access-token");
            assertThat(response.refreshToken()).isEqualTo("refresh-token");
            assertThat(response.tokenType()).isEqualTo("Bearer");
            assertThat(response.expiresIn()).isEqualTo(900);
            assertThat(response.user().id()).isEqualTo(7L);
        }

        @Test
        void rejectsAlreadyRegisteredEmailWithoutSaving() {
            when(userRepository.existsByEmail("asha@example.com")).thenReturn(true);

            assertThatThrownBy(() -> authService.register(
                    new RegisterRequest("Asha", "ASHA@example.com", "Planner2026")))
                    .isInstanceOf(EmailAlreadyExistsException.class);
            verify(userRepository, never()).saveAndFlush(any());
        }

        @Test
        void turnsConcurrentDuplicateInsertIntoConflict() {
            // Two requests passed the existsByEmail check at the same time; the database unique key catches it
            when(userRepository.existsByEmail("asha@example.com")).thenReturn(false);
            when(userRepository.saveAndFlush(any(User.class)))
                    .thenThrow(new DataIntegrityViolationException("uk_users_email"));

            assertThatThrownBy(() -> authService.register(
                    new RegisterRequest("Asha", "asha@example.com", "Planner2026")))
                    .isInstanceOf(EmailAlreadyExistsException.class);
        }
    }

    @Nested
    class Login {

        @Test
        void returnsTokensForCorrectPassword() {
            User user = savedUser(7L, "asha@example.com", Role.USER);
            when(userRepository.findByEmail("asha@example.com")).thenReturn(Optional.of(user));
            when(passwordEncoder.matches("Planner2026", STORED_HASH)).thenReturn(true);

            AuthResponse response = authService.login(new LoginRequest(" Asha@Example.com ", "Planner2026"));

            assertThat(response.accessToken()).isEqualTo("access-token");
            assertThat(response.user().email()).isEqualTo("asha@example.com");
            verify(jwtService).generateAccessToken(new AuthenticatedUser(7L, "asha@example.com", Role.USER));
        }

        @Test
        void rejectsWrongPassword() {
            User user = savedUser(7L, "asha@example.com", Role.USER);
            when(userRepository.findByEmail("asha@example.com")).thenReturn(Optional.of(user));
            when(passwordEncoder.matches("wrong", STORED_HASH)).thenReturn(false);

            assertThatThrownBy(() -> authService.login(new LoginRequest("asha@example.com", "wrong")))
                    .isInstanceOf(InvalidCredentialsException.class)
                    .hasMessage("Invalid email or password");
            verify(jwtService, never()).generateAccessToken(any());
        }

        @Test
        void rejectsUnknownEmailWithSameMessageAndStillChecksAPassword() {
            when(userRepository.findByEmail("nobody@example.com")).thenReturn(Optional.empty());

            assertThatThrownBy(() -> authService.login(new LoginRequest("nobody@example.com", "Planner2026")))
                    .isInstanceOf(InvalidCredentialsException.class)
                    .hasMessage("Invalid email or password");
            // Timing protection: a BCrypt comparison runs even though the user does not exist
            verify(passwordEncoder).matches("Planner2026", DUMMY_HASH);
        }
    }

    @Nested
    class Refresh {

        @Test
        void issuesNewTokensUsingCurrentUserDataFromDatabase() {
            // Token still says USER, but the user was promoted to ADMIN in the meantime
            when(jwtService.parseRefreshToken("refresh-token")).thenReturn(new TokenClaims(
                    7L, "asha@example.com", Role.USER, TokenType.REFRESH, "jti", Instant.now()));
            when(userRepository.findById(7L)).thenReturn(Optional.of(savedUser(7L, "asha@example.com", Role.ADMIN)));

            AuthResponse response = authService.refresh("refresh-token");

            assertThat(response.user().role()).isEqualTo(Role.ADMIN);
            verify(jwtService).generateAccessToken(eq(new AuthenticatedUser(7L, "asha@example.com", Role.ADMIN)));
        }

        @Test
        void rejectsTokenOfDeletedUser() {
            when(jwtService.parseRefreshToken("refresh-token")).thenReturn(new TokenClaims(
                    7L, "asha@example.com", Role.USER, TokenType.REFRESH, "jti", Instant.now()));
            when(userRepository.findById(7L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> authService.refresh("refresh-token")).isInstanceOf(InvalidTokenException.class);
        }

        @Test
        void propagatesInvalidToken() {
            when(jwtService.parseRefreshToken("bad")).thenThrow(new InvalidTokenException("expired"));

            assertThatThrownBy(() -> authService.refresh("bad")).isInstanceOf(InvalidTokenException.class);
            verify(userRepository, never()).findById(any());
        }
    }

    @Nested
    class CurrentUser {

        @Test
        void returnsUserFromDatabase() {
            when(userRepository.findById(7L)).thenReturn(Optional.of(savedUser(7L, "asha@example.com", Role.USER)));

            UserResponse response = authService.currentUser(new AuthenticatedUser(7L, "asha@example.com", Role.USER));

            assertThat(response.id()).isEqualTo(7L);
            assertThat(response.name()).isEqualTo("Asha");
            assertThat(response.createdAt()).isEqualTo(Instant.parse("2026-01-01T00:00:00Z"));
        }

        @Test
        void rejectsDeletedUser() {
            when(userRepository.findById(7L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> authService.currentUser(
                    new AuthenticatedUser(7L, "asha@example.com", Role.USER)))
                    .isInstanceOf(InvalidTokenException.class);
        }
    }
}
