package com.socialpublisher.cloud.api;

import java.time.Instant;
import java.util.List;

/** scopes is empty when the token response does not say what was granted. */
public record TokenSet(String accessToken, String refreshToken, Instant issuedAt, Instant expiresAt,
                       List<String> scopes) {
    @Override
    public String toString() {
        return "TokenSet[issuedAt=" + issuedAt + ", expiresAt=" + expiresAt + "]";
    }
}
