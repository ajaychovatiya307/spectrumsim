package com.spectrumsim.config;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.http.HttpServlet;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class CorrelationIdFilterTest {

    private final CorrelationIdFilter filter = new CorrelationIdFilter();

    @Test
    void reusesValidIncomingIdAndPutsItInMdcDuringTheRequest() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/health");
        request.addHeader(CorrelationIdFilter.HEADER_NAME, "client-abc-123");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> idSeenInsideRequest = new AtomicReference<>();

        filter.doFilter(request, response,
                new MockFilterChain(new HttpServlet() { },
                        (req, res, chain) -> idSeenInsideRequest.set(MDC.get(CorrelationIdFilter.MDC_KEY))));

        assertThat(idSeenInsideRequest.get()).isEqualTo("client-abc-123");
        assertThat(response.getHeader(CorrelationIdFilter.HEADER_NAME)).isEqualTo("client-abc-123");
    }

    @Test
    void generatesUuidWhenHeaderIsMissing() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(new MockHttpServletRequest("GET", "/"), response, new MockFilterChain());

        String id = response.getHeader(CorrelationIdFilter.HEADER_NAME);
        assertThat(id).isNotBlank();
        UUID.fromString(id); // throws if it is not a valid UUID
    }

    @Test
    void clearsMdcAfterTheRequest() throws Exception {
        filter.doFilter(new MockHttpServletRequest("GET", "/"), new MockHttpServletResponse(), new MockFilterChain());

        assertThat(MDC.get(CorrelationIdFilter.MDC_KEY)).isNull();
    }

    @Test
    void rejectsMalformedOrTooLongIds() {
        assertThat(CorrelationIdFilter.resolveCorrelationId("bad id\nFAKE LOG LINE")).isNotEqualTo("bad id\nFAKE LOG LINE");
        assertThat(CorrelationIdFilter.resolveCorrelationId("x".repeat(65))).hasSize(36); // replaced by a UUID
        assertThat(CorrelationIdFilter.resolveCorrelationId("")).hasSize(36);
        assertThat(CorrelationIdFilter.resolveCorrelationId(null)).hasSize(36);
    }
}
