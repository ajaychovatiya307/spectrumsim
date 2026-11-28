package com.spectrumsim.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.spectrumsim.TestcontainersConfiguration;
import com.spectrumsim.entity.Role;
import com.spectrumsim.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Repository tests against a real PostgreSQL (Testcontainers) with the Flyway schema.
 * {@code @DataJpaTest} starts only the JPA layer and rolls back each test, so tests do not affect each other.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE) // use PostgreSQL, not an in-memory DB
@Import(TestcontainersConfiguration.class)
class UserRepositoryTest {

    private static final String BCRYPT_HASH = "$2a$10$abcdefghijklmnopqrstuuABCDEFGHIJKLMNOPQRSTUVWXYZ01234";

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void savesUserAndGeneratesIdAndCreatedAt() {
        User saved = userRepository.saveAndFlush(new User("Asha", "asha@example.com", BCRYPT_HASH, Role.USER));

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getRole()).isEqualTo(Role.USER);
    }

    @Test
    void findsUserByEmail() {
        userRepository.saveAndFlush(new User("Ravi", "ravi@example.com", BCRYPT_HASH, Role.ADMIN));

        assertThat(userRepository.findByEmail("ravi@example.com"))
                .hasValueSatisfying(user -> {
                    assertThat(user.getName()).isEqualTo("Ravi");
                    assertThat(user.getRole()).isEqualTo(Role.ADMIN);
                    assertThat(user.getPasswordHash()).isEqualTo(BCRYPT_HASH);
                });
        assertThat(userRepository.findByEmail("nobody@example.com")).isEmpty();
    }

    @Test
    void existsByEmailReportsRegisteredEmails() {
        userRepository.saveAndFlush(new User("Meera", "meera@example.com", BCRYPT_HASH, Role.USER));

        assertThat(userRepository.existsByEmail("meera@example.com")).isTrue();
        assertThat(userRepository.existsByEmail("other@example.com")).isFalse();
    }

    @Test
    void emailIsStoredTrimmedAndLowercase() {
        userRepository.saveAndFlush(new User("Arun", "  Arun.K@Example.COM ", BCRYPT_HASH, Role.USER));

        assertThat(userRepository.findByEmail("arun.k@example.com")).isPresent();
    }

    @Test
    void duplicateEmailIsRejectedByTheDatabase() {
        userRepository.saveAndFlush(new User("First", "same@example.com", BCRYPT_HASH, Role.USER));

        // Different case, same normalized email -> unique constraint violation
        assertThatThrownBy(() ->
                userRepository.saveAndFlush(new User("Second", "SAME@example.com", BCRYPT_HASH, Role.USER)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void databaseRejectsUnknownRoleValues() {
        // Guards against bad data written outside the application (e.g. manual SQL)
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO users (name, email, password_hash, role) VALUES (?, ?, ?, ?)",
                "Hacker", "hacker@example.com", BCRYPT_HASH, "SUPERUSER"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void databaseDefaultsRoleAndCreatedAt() {
        jdbcTemplate.update("INSERT INTO users (name, email, password_hash) VALUES (?, ?, ?)",
                "Plain", "plain@example.com", BCRYPT_HASH);

        assertThat(userRepository.findByEmail("plain@example.com"))
                .hasValueSatisfying(user -> {
                    assertThat(user.getRole()).isEqualTo(Role.USER);
                    assertThat(user.getCreatedAt()).isNotNull();
                });
    }
}
