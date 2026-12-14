package com.socialpublisher.account;

import com.socialpublisher.platform.Platform;
import java.time.Instant;
import java.util.UUID;

/** A connected account. Tokens are not part of this type, so they cannot leak through the API. */
public record Account(UUID id, Platform platform, String externalId, String displayName, Instant expiresAt) {
}
