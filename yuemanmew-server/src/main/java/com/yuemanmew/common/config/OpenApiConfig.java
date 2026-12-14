package com.yuemanmew.common.config;

import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Springdoc grouping placeholder; phase 0 has no authentication scheme to document. */
@Configuration
public class OpenApiConfig {

    public static final String API_V1_GROUP = "api-v1";

    /**
     * Groups all versioned endpoints under a single OpenAPI document.
     *
     * @return grouped OpenAPI definition
     */
    @Bean
    public GroupedOpenApi apiV1Group() {
        return GroupedOpenApi.builder()
                .group(API_V1_GROUP)
                .pathsToMatch("/api/v1/**")
                .build();
    }
}
