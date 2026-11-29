package com.spectrumsim.service;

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
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Registration, login, token refresh and "who am I".
 * Logs only user ids, never emails, passwords or tokens.
 */
@Slf4j
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final UserMapper userMapper;

    /**
     * Hash of a random value, compared against when the email is unknown. Login then takes the same time
     * whether or not the email exists, so response timing does not reveal registered emails.
     */
    private final String dummyPasswordHash;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService,
                       UserMapper userMapper) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.userMapper = userMapper;
        this.dummyPasswordHash = passwordEncoder.encode("timing-equalizer-" + System.nanoTime());
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = User.normalizeEmail(request.email());
        if (userRepository.existsByEmail(email)) {
            throw new EmailAlreadyExistsException();
        }
        User user = new User(request.name().trim(), email, passwordEncoder.encode(request.password()), Role.USER);
        try {
            // Flush now so a duplicate inserted at the same moment by another request fails here, inside the try
            user = userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            throw new EmailAlreadyExistsException();
        }
        log.info("Registered user id={}", user.getId());
        return buildAuthResponse(user);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(User.normalizeEmail(request.email())).orElse(null);
        String hashToCheck = user != null ? user.getPasswordHash() : dummyPasswordHash;
        boolean passwordMatches = passwordEncoder.matches(request.password(), hashToCheck);

        if (user == null || !passwordMatches) {
            log.warn("Failed login attempt");
            throw new InvalidCredentialsException();
        }
        log.info("User id={} logged in", user.getId());
        return buildAuthResponse(user);
    }

    /**
     * Exchanges a valid refresh token for a new access + refresh token pair.
     * The user is re-read from the database, so a deleted user cannot refresh and a changed role takes effect.
     */
    @Transactional(readOnly = true)
    public AuthResponse refresh(String refreshToken) {
        Long userId = jwtService.parseRefreshToken(refreshToken).userId();
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new InvalidTokenException("User " + userId + " no longer exists"));
        return buildAuthResponse(user);
    }

    @Transactional(readOnly = true)
    public UserResponse currentUser(AuthenticatedUser principal) {
        return userRepository.findById(principal.id())
                .map(userMapper::toResponse)
                .orElseThrow(() -> new InvalidTokenException("User " + principal.id() + " no longer exists"));
    }

    private AuthResponse buildAuthResponse(User user) {
        AuthenticatedUser principal = AuthenticatedUser.from(user);
        return new AuthResponse(
                jwtService.generateAccessToken(principal),
                jwtService.generateRefreshToken(principal),
                AuthResponse.BEARER,
                jwtService.accessTokenTtl().toSeconds(),
                userMapper.toResponse(user));
    }
}
