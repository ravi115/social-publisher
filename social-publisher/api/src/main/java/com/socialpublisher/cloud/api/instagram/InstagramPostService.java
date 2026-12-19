package com.socialpublisher.cloud.api.instagram;

import java.util.UUID;
import tools.jackson.databind.JsonNode;

/** Single calls to Instagram for an account. They create no upload. */
public interface InstagramPostService {
    JsonNode list(UUID accountId, Integer limit, String after);

    JsonNode get(UUID accountId, String postId);
}
