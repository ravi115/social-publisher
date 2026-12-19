package com.socialpublisher.cloud.api.upload;

import java.time.Duration;

/** What one step leaves behind: the new status, and when to look at the upload again. */
public record StepResult(UploadStatus status, Duration nextIn) {
    public static StepResult now(UploadStatus status) {
        return new StepResult(status, Duration.ZERO);
    }

    public static StepResult later(UploadStatus status, Duration nextIn) {
        return new StepResult(status, nextIn);
    }

    public static StepResult published() {
        return new StepResult(UploadStatus.PUBLISHED, Duration.ZERO);
    }
}
