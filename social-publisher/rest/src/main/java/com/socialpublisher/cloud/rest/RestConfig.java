package com.socialpublisher.cloud.rest;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.socialpublisher.cloud.rest.base.model.Platform;
import com.socialpublisher.cloud.rest.base.model.PlatformResponse;
import com.socialpublisher.cloud.rest.base.model.SupportedPlatform;
import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.format.FormatterRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class RestConfig implements WebMvcConfigurer {

    /** Platform names in paths and queries are accepted in any case, as in request bodies. */
    @Override
    public void addFormatters(FormatterRegistry registry) {
        registry.addConverter(new Converter<String, Platform>() {
            @Override
            public Platform convert(String value) {
                return Platform.fromValue(value);
            }
        });
    }

    /** message and enabled are left out when they do not apply. */
    @Bean
    JsonMapperBuilderCustomizer omitAbsentPlatformFields() {
        return builder -> builder
                .addMixIn(PlatformResponse.class, NonNull.class)
                .addMixIn(SupportedPlatform.class, NonNull.class);
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private interface NonNull {
    }
}
