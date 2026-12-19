package com.socialpublisher.cloud.api.upload;

import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.PostType;
import java.util.UUID;
import tools.jackson.databind.JsonNode;

public interface UploadService {
    /** Checks the account and the request, saves the upload as ACCEPTED and returns. Sends nothing to the platform. */
    Upload accept(UUID accountId, PlatformType platform, PostType type, JsonNode request);

    UploadView get(UUID accountId, UUID uploadId);

    UploadPage list(UUID accountId, UploadFilter filter, int page, int size);
}
