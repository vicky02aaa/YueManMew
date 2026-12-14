package com.yuemanmew.common.trace;

import org.slf4j.MDC;

/** Trace id holder: MDC first, ThreadLocal as fallback, {@code unknown} as last resort. */
public final class TraceContext {

    public static final String MDC_KEY = "traceId";
    public static final String UNKNOWN = "unknown";

    private static final ThreadLocal<String> LOCAL_TRACE_ID = new ThreadLocal<>();

    private TraceContext() {
    }

    /**
     * Reads the current trace id.
     *
     * @return MDC value, ThreadLocal value, or {@code unknown}
     */
    public static String getTraceId() {
        String traceId = MDC.get(MDC_KEY);
        if (traceId == null || traceId.isBlank()) {
            traceId = LOCAL_TRACE_ID.get();
        }
        return traceId == null || traceId.isBlank() ? UNKNOWN : traceId;
    }

    /**
     * Stores the trace id in the ThreadLocal fallback.
     *
     * @param traceId trace id
     */
    public static void setTraceId(String traceId) {
        LOCAL_TRACE_ID.set(traceId);
    }

    /** Clears the ThreadLocal fallback. */
    public static void clear() {
        LOCAL_TRACE_ID.remove();
    }
}
