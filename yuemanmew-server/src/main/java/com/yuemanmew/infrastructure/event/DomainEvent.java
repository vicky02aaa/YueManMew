package com.yuemanmew.infrastructure.event;

import com.yuemanmew.common.trace.TraceContext;
import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

/**
 * Base class for domain events. Identity, occurrence time (UTC instant) and the
 * originating trace id are filled automatically; {@code type} is the concrete
 * class simple name.
 */
public abstract class DomainEvent implements Serializable {

    private final String eventId = UUID.randomUUID().toString();
    private final Instant occurredAt = Instant.now();
    private final String traceId = TraceContext.getTraceId();
    private final String type = getClass().getSimpleName();

    /** @return unique event id (uuid) */
    public String getEventId() {
        return eventId;
    }

    /** @return occurrence time as an ISO-8601 UTC instant */
    public Instant getOccurredAt() {
        return occurredAt;
    }

    /** @return trace id of the originating request */
    public String getTraceId() {
        return traceId;
    }

    /** @return event type (concrete class simple name) */
    public String getType() {
        return type;
    }
}
