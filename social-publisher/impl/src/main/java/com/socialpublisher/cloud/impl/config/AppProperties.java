package com.socialpublisher.cloud.impl.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app")
public record AppProperties(String apiKey, String encryptionKey) {
}
