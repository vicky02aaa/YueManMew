package com.yuemanmew.infrastructure.event;

import com.yuemanmew.infrastructure.event.DomainEvent;
import com.yuemanmew.infrastructure.event.EventPublisher;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Test-only event publisher that captures published events in memory.
 * Used by integration tests to assert the event contract (Docs/08 §3.4)
 * when RabbitMQ is unavailable (Docker absent on the build machine).
 */
public class InMemoryEventPublisher implements EventPublisher {

    /** One captured publication: event plus routing key. */
    public record PublishedEvent(DomainEvent event, String routingKey) {
    }

    private final List<PublishedEvent> published = new CopyOnWriteArrayList<>();

    @Override
    public void publish(DomainEvent event, String routingKey) {
        published.add(new PublishedEvent(event, routingKey));
    }

    /** @return all captured publications in publish order */
    public List<PublishedEvent> getPublished() {
        return List.copyOf(published);
    }

    /** Clears captured publications (call between tests). */
    public void clear() {
        published.clear();
    }
}
