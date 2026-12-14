package com.ecommerce.order.config;

import org.hibernate.cfg.AvailableSettings;
import org.hibernate.type.format.AbstractJsonFormatMapper;
import org.springframework.boot.hibernate.autoconfigure.HibernatePropertiesCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.ObjectMapper;

import java.lang.reflect.Type;

/**
 * Configures Hibernate JSONB serialization to use Spring's Jackson 3 ObjectMapper (including Java Time support).
 */
@Configuration
public class HibernateJsonConfig {

    @Bean
    public HibernatePropertiesCustomizer jsonFormatMapperCustomizer(ObjectMapper objectMapper) {
        return properties -> properties.put(
                AvailableSettings.JSON_FORMAT_MAPPER,
                new AbstractJsonFormatMapper() {
                    @Override
                    protected <T> T fromString(CharSequence charSequence, Type type) {
                        return objectMapper.readValue(
                                charSequence.toString(),
                                objectMapper.constructType(type)
                        );
                    }

                    @Override
                    protected <T> String toString(T value, Type type) {
                        return objectMapper.writerFor(objectMapper.constructType(type))
                                .writeValueAsString(value);
                    }
                }
        );
    }
}
