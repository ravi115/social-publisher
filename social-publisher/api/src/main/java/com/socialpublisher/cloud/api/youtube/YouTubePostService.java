package com.socialpublisher.cloud.api.youtube;

import java.util.UUID;
import tools.jackson.databind.JsonNode;

public interface YouTubePostService {
    JsonNode list(UUID accountId, Integer maxResults, String pageToken);

    JsonNode get(UUID accountId, String videoId);

    JsonNode change(UUID accountId, String videoId, JsonNode body);

    void delete(UUID accountId, String videoId);
}
