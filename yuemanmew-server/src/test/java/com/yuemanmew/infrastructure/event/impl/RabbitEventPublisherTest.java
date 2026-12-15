package com.yuemanmew.infrastructure.event.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuemanmew.common.config.JacksonConfig;
import com.yuemanmew.common.config.RabbitMQConfig;
import com.yuemanmew.infrastructure.event.events.BookUploadedEvent;
import com.yuemanmew.module.book.enums.BookFormat;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * Regression tests for the RabbitMQ exchange-declaration defect: with
 * {@code rabbitAdmin.autoStartup=false} the durable exchange was never declared, so
 * every publish hit a 404 NOT_FOUND and was silently degraded to a warn log.
 */
class RabbitEventPublisherTest {

    private RabbitTemplate rabbitTemplate;
    private RabbitAdmin rabbitAdmin;
    private TopicExchange exchange;
    private RabbitEventPublisher publisher;

    @BeforeEach
    void setUp() {
        rabbitTemplate = mock(RabbitTemplate.class);
        rabbitAdmin = mock(RabbitAdmin.class);
        ObjectMapper objectMapper = new JacksonConfig().objectMapper();
        exchange = new RabbitMQConfig().domainTopicExchange();
        publisher = new RabbitEventPublisher(rabbitTemplate, objectMapper, rabbitAdmin, exchange);
    }

    @Test
    void declaresExchangeBeforeFirstPublish() {
        publisher.publish(event(), RabbitMQConfig.ROUTING_KEY_BOOK_UPLOADED);

        InOrder order = inOrder(rabbitAdmin, rabbitTemplate);
        order.verify(rabbitAdmin).declareExchange(exchange);
        order.verify(rabbitTemplate).send(eq(RabbitMQConfig.DOMAIN_TOPIC_EXCHANGE),
                eq(RabbitMQConfig.ROUTING_KEY_BOOK_UPLOADED), any(Message.class));
    }

    @Test
    void declaresExchangeOnlyOnceForRepeatedPublishes() {
        publisher.publish(event(), RabbitMQConfig.ROUTING_KEY_BOOK_UPLOADED);
        publisher.publish(event(), RabbitMQConfig.ROUTING_KEY_BOOK_DELETED);

        verify(rabbitAdmin, times(1)).declareExchange(exchange);
        verify(rabbitTemplate, times(2)).send(eq(RabbitMQConfig.DOMAIN_TOPIC_EXCHANGE),
                anyString(), any(Message.class));
    }

    @Test
    void retriesDeclarationWhenBrokerIsAbsentWithoutAbortingBusiness() {
        doThrow(new AmqpException("broker unavailable")).when(rabbitAdmin).declareExchange(exchange);

        assertDoesNotThrow(() -> publisher.publish(event(), RabbitMQConfig.ROUTING_KEY_BOOK_UPLOADED));
        verify(rabbitTemplate, never()).send(anyString(), anyString(), any(Message.class));

        doNothing().when(rabbitAdmin).declareExchange(exchange);
        assertDoesNotThrow(() -> publisher.publish(event(), RabbitMQConfig.ROUTING_KEY_BOOK_UPLOADED));
        verify(rabbitAdmin, times(2)).declareExchange(exchange);
        verify(rabbitTemplate).send(eq(RabbitMQConfig.DOMAIN_TOPIC_EXCHANGE),
                eq(RabbitMQConfig.ROUTING_KEY_BOOK_UPLOADED), any(Message.class));
    }

    @Test
    void keepsPersistentJsonPayloadContract() {
        publisher.publish(event(), RabbitMQConfig.ROUTING_KEY_BOOK_UPLOADED);

        ArgumentCaptor<Message> captor = ArgumentCaptor.forClass(Message.class);
        verify(rabbitTemplate).send(eq(RabbitMQConfig.DOMAIN_TOPIC_EXCHANGE),
                eq(RabbitMQConfig.ROUTING_KEY_BOOK_UPLOADED), captor.capture());
        MessageProperties properties = captor.getValue().getMessageProperties();
        assertEquals(MessageProperties.CONTENT_TYPE_JSON, properties.getContentType());
        assertEquals(MessageDeliveryMode.PERSISTENT, properties.getDeliveryMode());
        assertTrue(new String(captor.getValue().getBody(), StandardCharsets.UTF_8)
                .contains("\"type\":\"BookUploadedEvent\""));
    }

    private BookUploadedEvent event() {
        return new BookUploadedEvent("book-uuid", "title", BookFormat.EPUB);
    }
}
