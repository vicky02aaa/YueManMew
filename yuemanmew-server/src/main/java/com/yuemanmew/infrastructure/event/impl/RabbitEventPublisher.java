package com.yuemanmew.infrastructure.event.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuemanmew.common.config.RabbitMQConfig;
import com.yuemanmew.infrastructure.event.DomainEvent;
import com.yuemanmew.infrastructure.event.EventPublisher;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

/**
 * RabbitMQ-backed event publisher. Delivery failures (broker absent is a normal state,
 * see the phase 0 {@code rabbitAdmin.autoStartup=false} decision) degrade to a warn log
 * and never abort the business flow.
 *
 * <p>Because the {@link RabbitAdmin} bean opts out of context-refresh declarations, the
 * durable domain exchange is declared lazily on the first publish, immediately before
 * the first {@code send}. Declaration is idempotent on the broker and is retried on a
 * later publish if the broker was unavailable.</p>
 */
@Slf4j
@Component
public class RabbitEventPublisher implements EventPublisher {

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;
    private final RabbitAdmin rabbitAdmin;
    private final TopicExchange domainTopicExchange;
    private boolean exchangeDeclared = false;

    /**
     * Creates the publisher.
     *
     * @param rabbitTemplate      amqp template
     * @param objectMapper        shared application mapper for JSON bodies
     * @param rabbitAdmin         admin used to declare the domain exchange lazily
     * @param domainTopicExchange the configured durable topic exchange
     */
    public RabbitEventPublisher(RabbitTemplate rabbitTemplate, ObjectMapper objectMapper,
                                RabbitAdmin rabbitAdmin, TopicExchange domainTopicExchange) {
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
        this.rabbitAdmin = rabbitAdmin;
        this.domainTopicExchange = domainTopicExchange;
    }

    @Override
    public void publish(DomainEvent event, String routingKey) {
        try {
            byte[] payload = objectMapper.writeValueAsBytes(event);
            ensureExchangeDeclared();
            MessageProperties properties = new MessageProperties();
            properties.setContentType(MessageProperties.CONTENT_TYPE_JSON);
            properties.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
            rabbitTemplate.send(RabbitMQConfig.DOMAIN_TOPIC_EXCHANGE, routingKey, new Message(payload, properties));
            log.info("Domain event published type={} routingKey={}", event.getType(), routingKey);
        } catch (AmqpException | JsonProcessingException exception) {
            log.warn("领域事件发布失败，降级为日志（不阻断业务）type={} routingKey={} reason={}",
                    event.getType(), routingKey, exception.getMessage());
        }
    }

    /**
     * Declares the durable topic exchange once, just before the first send. The
     * {@code synchronized} guard keeps concurrent first publishes from declaring twice;
     * a failed declaration leaves the flag unset so a later publish retries when the
     * broker returns.
     */
    private synchronized void ensureExchangeDeclared() {
        if (exchangeDeclared) {
            return;
        }
        rabbitAdmin.declareExchange(domainTopicExchange);
        exchangeDeclared = true;
        log.debug("Domain topic exchange declared name={}", domainTopicExchange.getName());
    }
}
