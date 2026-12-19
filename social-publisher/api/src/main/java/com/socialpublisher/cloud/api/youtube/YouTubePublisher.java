package com.socialpublisher.cloud.api.youtube;

import com.socialpublisher.cloud.api.TokenSet;
import java.io.InputStream;
import tools.jackson.databind.JsonNode;

/** The YouTube calls an upload makes, and the single calls of the post service. */
public interface YouTubePublisher {
    /** Starts a resumable upload with the caller's fields and returns the upload address. */
    String start(JsonNode body, long size, String contentType, boolean notifySubscribers, TokenSet tokens);

    /** Asks YouTube how many bytes it has. */
    ResumeState received(String uploadUri, long size, TokenSet tokens);

    /** Sends bytes first..last (inclusive) of a file of size bytes. */
    ResumeState send(String uploadUri, InputStream bytes, long first, long last, long size, TokenSet tokens);

    void setCover(String videoId, InputStream image, long length, String contentType, TokenSet tokens);

    JsonNode uploads(Integer maxResults, String pageToken, TokenSet tokens);

    /** The video with snippet, status and processingDetails; empty (missing node) if YouTube has none. */
    JsonNode video(String videoId, TokenSet tokens);

    JsonNode update(String videoId, JsonNode body, TokenSet tokens);

    void delete(String videoId, TokenSet tokens);
}
