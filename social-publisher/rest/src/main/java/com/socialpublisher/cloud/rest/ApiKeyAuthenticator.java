package com.socialpublisher.cloud.rest;

import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class ApiKeyAuthenticator implements RequestAuthenticator {
    private final byte[] expectedKey;

    public ApiKeyAuthenticator(@Value("${app.api-key}") String apiKey) {
        if (apiKey.isBlank()) {
            throw new IllegalStateException("APP_API_KEY must be set");
        }
        this.expectedKey = apiKey.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public boolean authenticate(HttpServletRequest request) {
        String given = request.getHeader("X-API-Key");
        return given != null && MessageDigest.isEqual(expectedKey, given.getBytes(StandardCharsets.UTF_8));
    }
}
