package com.spectrumsim.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Gives every request a correlation ID so all log lines of one request can be found together.
 * <ul>
 *   <li>Uses the incoming {@code X-Correlation-Id} header if it is present and well-formed,
 *       otherwise generates a new UUID.</li>
 *   <li>Stores it in the logging MDC under {@code correlationId} (printed in every log line).</li>
 *   <li>Returns it to the client in the {@code X-Correlation-Id} response header.</li>
 * </ul>
 * Runs first (highest precedence), before Spring Security, so even rejected requests are traceable.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationIdFilter extends OncePerRequestFilter {

    public static final String HEADER_NAME = "X-Correlation-Id";
    public static final String MDC_KEY = "correlationId";

    /** Only short IDs of safe characters are accepted, so clients cannot inject junk into our logs. */
    private static final Pattern VALID_ID = Pattern.compile("[A-Za-z0-9._-]{1,64}");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String correlationId = resolveCorrelationId(request.getHeader(HEADER_NAME));
        MDC.put(MDC_KEY, correlationId);
        response.setHeader(HEADER_NAME, correlationId);
        try {
            chain.doFilter(request, response);
        } finally {
            // Threads are reused by the server: always clean up, or the next request would inherit this ID
            MDC.remove(MDC_KEY);
        }
    }

    static String resolveCorrelationId(String headerValue) {
        if (headerValue != null && VALID_ID.matcher(headerValue).matches()) {
            return headerValue;
        }
        return UUID.randomUUID().toString();
    }
}
