package com.spectrumsim.repository;

import com.spectrumsim.entity.User;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Database access for {@link User}. Spring Data generates the SQL from the method names.
 * Callers must pass an already-normalized email (see {@link User#normalizeEmail(String)}).
 */
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);
}
