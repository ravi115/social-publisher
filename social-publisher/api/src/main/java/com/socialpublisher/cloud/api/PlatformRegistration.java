package com.socialpublisher.cloud.api;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** A platform as registered in this installation. */
public record PlatformRegistration(UUID id, PlatformType platform, Map<String, String> appConfig, boolean enabled,
                                   String statusMessage, String callbackUrl, Instant createdAt, Instant updatedAt) {
}
