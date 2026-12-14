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
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

/**
 * RabbitMQ-backed event publisher. Delivery failures (broker absent is a normal state,
 * see the phase 0 {@code rabbitAdmin.autoStartup=false} decision) degrade to a warn log
 * and never abort the business flow.
 */
@Slf4j
@Component
public class RabbitEventPublisher implements EventPublisher {

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;

    /**
     * Creates the publisher.
     *
     * @param rabbitTemplate amqp template
     * @param objectMapper   shared application mapper for JSON bodies
     */
    public RabbitEventPublisher(RabbitTemplate rabbitTemplate, ObjectMapper objectMapper) {
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public void publish(DomainEvent event, String routingKey) {
        try {
            byte[] payload = objectMapper.writeValueAsBytes(event);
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
}
