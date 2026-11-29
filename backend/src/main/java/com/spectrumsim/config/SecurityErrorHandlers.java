package com.spectrumsim.config;

import com.spectrumsim.dto.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

/**
 * Writes 401 and 403 responses from Spring Security in the same {@link ErrorResponse} JSON as the rest of
 * the API. These errors happen in the security filter chain, before any controller, so the
 * {@code GlobalExceptionHandler} never sees them.
 */
@Component
public class SecurityErrorHandlers implements AuthenticationEntryPoint, AccessDeniedHandler {

    static final String UNAUTHORIZED_MESSAGE = "Authentication required: provide a valid access token";
    static final String FORBIDDEN_MESSAGE = "You do not have permission to access this resource";

    private final ErrorResponseWriter errorResponseWriter;

    public SecurityErrorHandlers(ErrorResponseWriter errorResponseWriter) {
        this.errorResponseWriter = errorResponseWriter;
    }

    /** No token, or an invalid/expired one, on a protected endpoint → 401. */
    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        // Standard hint telling the client which authentication scheme to use
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        errorResponseWriter.write(response, HttpStatus.UNAUTHORIZED, UNAUTHORIZED_MESSAGE, request);
    }

    /** Valid token, but the user's role is not allowed → 403. */
    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException {
        errorResponseWriter.write(response, HttpStatus.FORBIDDEN, FORBIDDEN_MESSAGE, request);
    }
}
