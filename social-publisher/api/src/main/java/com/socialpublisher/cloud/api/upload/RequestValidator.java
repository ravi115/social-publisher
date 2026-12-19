package com.socialpublisher.cloud.api.upload;

import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.PostType;
import tools.jackson.databind.JsonNode;

/** Checks only what is needed to run the upload; the platform refuses the rest. */
public interface RequestValidator {
    PlatformType platform();

    /** Throws {@link com.socialpublisher.cloud.api.InvalidRequestException} naming the field. */
    void validate(PostType type, JsonNode request);
}
