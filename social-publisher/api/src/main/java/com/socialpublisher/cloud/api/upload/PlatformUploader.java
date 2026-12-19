package com.socialpublisher.cloud.api.upload;

import com.socialpublisher.cloud.api.PlatformType;
import java.util.Optional;

/** Does the steps of one platform's uploads. The worker knows nothing else about the platform. */
public interface PlatformUploader {
    PlatformType platform();

    /**
     * Does the next step of the upload and saves what the platform returned in the platform's own table before
     * it returns. Throws {@link com.socialpublisher.cloud.api.PlatformCallException} for a platform failure.
     */
    StepResult step(Upload upload, UploadContext context);

    /** The post ID and link, once the platform has handed them back. */
    Optional<UploadResult> result(Upload upload);
}
