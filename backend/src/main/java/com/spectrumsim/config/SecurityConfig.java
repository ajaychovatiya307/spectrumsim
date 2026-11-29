package com.spectrumsim.config;

import com.spectrumsim.service.JwtService;
import com.spectrumsim.service.RateLimitService;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.filter.CorsFilter;

/**
 * Stateless JWT security.
 * <ul>
 *   <li>No sessions, no cookies, no login form: every request proves who it is with a Bearer access token.</li>
 *   <li>Public: auth endpoints, health checks, API docs. Everything else requires a valid token.</li>
 *   <li>Actuator endpoints other than health/info (e.g. metrics) are for ADMIN users only.</li>
 *   <li>Register, login and refresh are rate limited per client IP.</li>
 * </ul>
 */
@Configuration
@EnableWebSecurity
@EnableConfigurationProperties({JwtProperties.class, RateLimitProperties.class})
public class SecurityConfig {

    /** Endpoints anyone may call without a token. */
    private static final String[] PUBLIC_ENDPOINTS = {
            "/api/v1/auth/register",
            "/api/v1/auth/login",
            "/api/v1/auth/refresh",
            "/api/v1/health",
            "/actuator/health/**",
            "/actuator/info",
            "/v3/api-docs/**",
            "/swagger-ui/**",
            "/swagger-ui.html",
            // Spring Boot's error page: must stay reachable, or every error would turn into a 401
            "/error"
    };

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, JwtService jwtService,
                                                   SecurityErrorHandlers errorHandlers,
                                                   RateLimitService rateLimitService,
                                                   ErrorResponseWriter errorResponseWriter) throws Exception {
        http
                // Use the CorsConfigurationSource bean from CorsConfig (answers browser preflight requests)
                .cors(Customizer.withDefaults())
                // CSRF attacks abuse cookies the browser sends automatically; we use no cookies, only headers
                .csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers(PUBLIC_ENDPOINTS).permitAll()
                        .requestMatchers("/actuator/**").hasRole("ADMIN")
                        .anyRequest().authenticated())
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(errorHandlers) // 401 as standard error JSON
                        .accessDeniedHandler(errorHandlers))     // 403 as standard error JSON
                // Rate limit right after CORS, so a 429 still carries CORS headers the browser can read
                .addFilterAfter(new AuthRateLimitFilter(rateLimitService, errorResponseWriter), CorsFilter.class)
                // Check the Bearer token before Spring's own (unused) username/password filter position
                .addFilterBefore(new JwtAuthenticationFilter(jwtService), UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    /**
     * BCrypt: a slow, salted hash made for passwords. The same password gives a different hash every time,
     * and checking a guess takes long enough to make brute force impractical.
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
