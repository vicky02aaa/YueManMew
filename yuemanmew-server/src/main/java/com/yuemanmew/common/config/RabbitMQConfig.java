package com.yuemanmew.common.config;

import org.springframework.amqp.core.ExchangeBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Phase 0 declares the domain topic exchange only; queues and bindings arrive with phase 1. */
@Configuration
public class RabbitMQConfig {

    public static final String DOMAIN_TOPIC_EXCHANGE = "yue.domain.topic";
    public static final String ROUTING_KEY_BOOK_UPLOADED = "book.uploaded";
    public static final String ROUTING_KEY_BOOK_DELETED = "book.deleted";
    public static final String ROUTING_KEY_CONVERT_REQUESTED = "convert.requested";
    public static final String ROUTING_KEY_CONVERT_COMPLETED = "convert.completed";

    /**
     * Declares the durable domain topic exchange.
     *
     * @return topic exchange
     */
    @Bean
    public TopicExchange domainTopicExchange() {
        return ExchangeBuilder.topicExchange(DOMAIN_TOPIC_EXCHANGE).durable(true).build();
    }

    /**
     * Defers exchange declaration until a connection is actually used, so phase 0 can start
     * even when the broker is temporarily unavailable.
     *
     * @param connectionFactory RabbitMQ connection factory
     * @return RabbitAdmin with startup declaration disabled
     */
    @Bean
    public RabbitAdmin rabbitAdmin(ConnectionFactory connectionFactory) {
        RabbitAdmin admin = new RabbitAdmin(connectionFactory);
        admin.setAutoStartup(false);
        return admin;
    }
}
