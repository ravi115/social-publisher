package com.socialpublisher.cloud.api;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** A connected account. Tokens are deliberately not part of it. */
public record Account(UUID id, PlatformType platform, String externalId, String username, String displayName,
                      String pictureUrl, List<String> scopes, Instant tokenIssuedAt, Instant expiresAt,
                      boolean renewable, Instant createdAt, Instant updatedAt) {

    public AccountStatus status() {
        return expiresAt != null && expiresAt.isBefore(Instant.now()) && !renewable
                ? AccountStatus.EXPIRED : AccountStatus.CONNECTED;
    }
}
