package com.yuemanmew.infrastructure.event;

/**
 * Domain event publishing abstraction. The production implementation delivers to
 * RabbitMQ; tests may replace it with an in-memory capturing implementation.
 */
public interface EventPublisher {

    /**
     * Publishes a domain event. Implementations must degrade gracefully (log and
     * continue) when the transport is unavailable; event publishing must never
     * block the upload business flow.
     *
     * @param event      domain event
     * @param routingKey topic routing key (e.g. {@code book.uploaded})
     */
    void publish(DomainEvent event, String routingKey);
}
