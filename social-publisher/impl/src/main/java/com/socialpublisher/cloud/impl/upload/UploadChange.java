package com.socialpublisher.cloud.impl.upload;

import com.socialpublisher.cloud.api.upload.UploadError;
import com.socialpublisher.cloud.api.upload.UploadStatus;
import java.time.Instant;

/** What a finished step writes back. The hold (claimed_until) is always cleared with it. */
public record UploadChange(UploadStatus status, int attempts, Instant nextRunAt, UploadError error) {
}
