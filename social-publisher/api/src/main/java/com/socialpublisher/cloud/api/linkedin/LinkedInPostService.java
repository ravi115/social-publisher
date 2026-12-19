package com.socialpublisher.cloud.api.linkedin;

import java.util.UUID;
import tools.jackson.databind.JsonNode;

public interface LinkedInPostService {
    JsonNode get(UUID accountId, String postId);

    void change(UUID accountId, String postId, JsonNode body);

    void delete(UUID accountId, String postId);
}
