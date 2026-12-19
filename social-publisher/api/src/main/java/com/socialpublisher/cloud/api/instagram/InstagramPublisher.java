package com.socialpublisher.cloud.api.instagram;

import com.socialpublisher.cloud.api.TokenSet;
import java.util.Map;
import tools.jackson.databind.JsonNode;

/** The Instagram calls an upload makes. Fields are sent as given. */
public interface InstagramPublisher {
    /** Creates a container for the Instagram user and returns its ID. */
    String createContainer(String igUserId, Map<String, Object> fields, TokenSet tokens);

    ContainerStatus containerStatus(String containerId, TokenSet tokens);

    /** Publishes the container and returns the media ID. */
    String publish(String igUserId, String containerId, TokenSet tokens);

    /** id, permalink, media_type, media_product_type, timestamp. */
    JsonNode media(String mediaId, TokenSet tokens);

    JsonNode recentMedia(String igUserId, Integer limit, String after, TokenSet tokens);
}
