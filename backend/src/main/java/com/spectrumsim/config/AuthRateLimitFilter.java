package com.spectrumsim.config;

import com.spectrumsim.service.RateLimitService;
import com.spectrumsim.service.RateLimitService.RateLimitResult;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Limits how often one client IP may call the public auth endpoints, to slow down password guessing
 * and mass account creation. Over the limit → 429 Too Many Requests with a {@code Retry-After} header.
 * <p>
 * Each endpoint has its own budget, so failed logins do not block registration and vice versa.
 * Added to the security chain right after CORS (see {@link SecurityConfig}), so browsers can read the 429.
 * <p>
 * The client IP is {@code request.getRemoteAddr()}. Behind a reverse proxy this is the proxy's address
 * unless forwarded headers are enabled ({@code server.forward-headers-strategy}) for the deployment.
 */
@Slf4j
public class AuthRateLimitFilter extends OncePerRequestFilter {

    static final String TOO_MANY_REQUESTS_MESSAGE = "Too many attempts. Please wait and try again.";

    private static final Set<String> LIMITED_PATHS =
            Set.of("/api/v1/auth/register", "/api/v1/auth/login", "/api/v1/auth/refresh");

    private final RateLimitService rateLimitService;
    private final ErrorResponseWriter errorResponseWriter;

    public AuthRateLimitFilter(RateLimitService rateLimitService, ErrorResponseWriter errorResponseWriter) {
        this.rateLimitService = rateLimitService;
        this.errorResponseWriter = errorResponseWriter;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !HttpMethod.POST.matches(request.getMethod()) || !LIMITED_PATHS.contains(request.getRequestURI());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String key = request.getRequestURI() + ":" + request.getRemoteAddr();
        RateLimitResult result = rateLimitService.tryConsume(key);
        if (result.allowed()) {
            chain.doFilter(request, response);
            return;
        }
        long retryAfterSeconds = Math.max(1, (long) Math.ceil(result.retryAfter().toMillis() / 1000.0));
        log.warn("Rate limit exceeded on {} (retry after {}s)", request.getRequestURI(), retryAfterSeconds);
        response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfterSeconds));
        errorResponseWriter.write(response, HttpStatus.TOO_MANY_REQUESTS, TOO_MANY_REQUESTS_MESSAGE, request);
    }
}
