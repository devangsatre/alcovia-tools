package com.alcovia.tools.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.json.JsonMapper;

/**
 * The single JSON mapper used by the whole application.
 *
 * <p>Every dataset file and every tool response uses snake_case, while the Java records use
 * camelCase, so the naming strategy lives here instead of on individual records.</p>
 *
 * <p>Unknown JSON properties are ignored on purpose: the source files carry fields the domain
 * model deliberately does not hold (for example parent phone numbers and e-mail addresses),
 * and those values must never travel into the application.</p>
 */
@Configuration
public class JacksonConfig {

    @Bean
    public JsonMapper jsonMapper() {
        return JsonMapper.builder()
                .propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .build();
    }
}
