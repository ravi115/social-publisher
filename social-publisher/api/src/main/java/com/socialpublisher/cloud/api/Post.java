package com.socialpublisher.cloud.api;

import java.time.Instant;
import java.util.UUID;

public record Post(UUID id, UUID accountId, Status status, String title, String caption, String externalId,
                   String error, Instant createdAt) {

    /** UNKNOWN: the app stopped mid-publish. Check the platform before sending again. */
    public enum Status { PUBLISHING, PUBLISHED, FAILED, UNKNOWN }
}
