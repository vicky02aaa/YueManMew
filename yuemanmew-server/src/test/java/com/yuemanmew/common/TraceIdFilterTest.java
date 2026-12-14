package com.yuemanmew.common;

import com.yuemanmew.common.trace.TraceContext;
import com.yuemanmew.common.trace.TraceIdFilter;
import jakarta.servlet.FilterChain;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Unit tests for trace id generation, propagation and MDC cleanup. */
class TraceIdFilterTest {

    private static final Pattern HEX_32 = Pattern.compile("[0-9a-f]{32}");

    private final TraceIdFilter filter = new TraceIdFilter();

    @AfterEach
    void tearDown() {
        MDC.clear();
        TraceContext.clear();
    }

    @Test
    void generatesTraceIdWhenHeaderMissing() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        String[] observed = new String[1];
        FilterChain chain = (req, res) -> observed[0] = MDC.get(TraceContext.MDC_KEY);

        filter.doFilter(request, response, chain);

        String traceId = response.getHeader(TraceIdFilter.HEADER_NAME);
        assertNotNull(traceId);
        assertTrue(HEX_32.matcher(traceId).matches());
        assertEquals(traceId, observed[0]);
        assertEquals(TraceContext.UNKNOWN, TraceContext.getTraceId());
        assertEquals(null, MDC.get(TraceContext.MDC_KEY));
    }

    @Test
    void propagatesAndNormalizesValidHeader() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        String incoming = "ABCDEF0123456789ABCDEF0123456789";
        request.addHeader(TraceIdFilter.HEADER_NAME, incoming);
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (req, res) -> {
        });

        assertEquals(incoming.toLowerCase(), response.getHeader(TraceIdFilter.HEADER_NAME));
    }

    @Test
    void rejectsMalformedHeaderAndGeneratesNewId() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(TraceIdFilter.HEADER_NAME, "not-a-valid-trace-id");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (req, res) -> {
        });

        String traceId = response.getHeader(TraceIdFilter.HEADER_NAME);
        assertNotNull(traceId);
        assertTrue(HEX_32.matcher(traceId).matches());
        assertNotEquals("not-a-valid-trace-id", traceId);
    }

    @Test
    void traceContextFallsBackToUnknownOutsideRequest() {
        assertEquals(TraceContext.UNKNOWN, TraceContext.getTraceId());
        TraceContext.setTraceId("fixed-id");
        assertEquals("fixed-id", TraceContext.getTraceId());
        MDC.put(TraceContext.MDC_KEY, "mdc-id");
        assertEquals("mdc-id", TraceContext.getTraceId());
        TraceContext.clear();
        MDC.clear();
        assertEquals(TraceContext.UNKNOWN, TraceContext.getTraceId());
    }
}
