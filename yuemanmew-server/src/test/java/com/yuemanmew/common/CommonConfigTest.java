package com.yuemanmew.common;

import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.yuemanmew.common.config.JacksonConfig;
import com.yuemanmew.common.config.MybatisPlusConfig;
import com.yuemanmew.common.config.OpenApiConfig;
import com.yuemanmew.common.config.RabbitMQConfig;
import com.yuemanmew.common.config.StorageProperties;
import com.yuemanmew.common.config.WebMvcConfig;
import com.yuemanmew.module.book.entity.Book;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.apache.ibatis.reflection.MetaObject;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/** Unit tests for common configuration beans without a Spring context or database. */
class CommonConfigTest {

    @Test
    void storagePropertiesHavePhaseZeroDefaults() {
        StorageProperties properties = new StorageProperties();
        assertEquals(500, properties.getMaxUploadMb());
        assertEquals(500, properties.getMaxUncompressedMb());
        assertEquals(List.of("EPUB", "PDF", "TXT"), properties.getAllowedFormats());
        assertNotNull(properties.getRootPath());

        properties.setRootPath("/tmp/books");
        properties.setMaxUploadMb(100);
        properties.setMaxUncompressedMb(200);
        properties.setAllowedFormats(List.of("PDF"));
        assertEquals("/tmp/books", properties.getRootPath());
        assertEquals(100, properties.getMaxUploadMb());
        assertEquals(200, properties.getMaxUncompressedMb());
        assertEquals(List.of("PDF"), properties.getAllowedFormats());
    }

    @Test
    void corsPolicyExposesTraceHeaders() {
        WebMvcConfig config = new WebMvcConfig();
        ReflectionTestUtils.setField(config, "allowedOriginPatterns", "http://localhost:*, http://127.0.0.1:*");
        CorsConfigurationSource source = config.corsConfigurationSource();
        CorsConfiguration cors = source.getCorsConfiguration(new MockHttpServletRequest());

        assertNotNull(cors);
        assertEquals(List.of("http://localhost:*", "http://127.0.0.1:*"), cors.getAllowedOriginPatterns());
        assertEquals(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"), cors.getAllowedMethods());
        assertEquals(List.of("X-Trace-Id", "Content-Range"), cors.getExposedHeaders());
        assertTrue(cors.getAllowCredentials());
    }

    @Test
    void paginationInterceptorUsesSingleMySqlInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusConfig().paginationInterceptor();
        assertEquals(1, interceptor.getInterceptors().size());
    }

    @Test
    void auditFieldsAreFilledInUtc() {
        Book book = new Book();
        MetaObject metaObject = new Configuration().newMetaObject(book);
        com.baomidou.mybatisplus.core.handlers.MetaObjectHandler handler =
                new MybatisPlusConfig().metaObjectHandler();

        handler.insertFill(metaObject);
        assertNotNull(book.getCreatedAt());
        assertNotNull(book.getUpdatedAt());
        assertTrue(Duration.between(book.getCreatedAt(), LocalDateTime.now(ZoneOffset.UTC)).abs()
                .compareTo(Duration.ofMinutes(1)) < 0);

        book.setUpdatedAt(null);
        handler.updateFill(metaObject);
        assertNotNull(book.getUpdatedAt());
    }

    @Test
    void rabbitAndOpenApiPlaceholdersAreRegistered() {
        assertEquals("yue.domain.topic", new RabbitMQConfig().domainTopicExchange().getName());
        assertEquals("topic", new RabbitMQConfig().domainTopicExchange().getType());
        assertTrue(new RabbitMQConfig().domainTopicExchange().isDurable());
        assertEquals("book.uploaded", RabbitMQConfig.ROUTING_KEY_BOOK_UPLOADED);
        assertFalse(new RabbitMQConfig().rabbitAdmin(mock(ConnectionFactory.class)).isAutoStartup());
        assertEquals("api-v1", new OpenApiConfig().apiV1Group().getGroup());
        assertFalse(new JacksonConfig().objectMapper().isEnabled(
                com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS));
    }
}
