package com.socialpublisher.cloud.api.upload;

import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.PostType;
import java.time.Instant;
import java.util.UUID;
import tools.jackson.databind.JsonNode;

/** One row of the upload table, as a plain object. What a {@link PlatformUploader} is given. */
public record Upload(UUID accountId, UUID id, PlatformType platform, PostType postType, JsonNode request,
                     UploadStatus status, UploadError error, int attempts, Instant nextRunAt, Instant claimedUntil,
                     Instant createdAt, Instant updatedAt) {
}
