package com.socialpublisher.cloud.api.linkedin;

import com.socialpublisher.cloud.api.TokenSet;
import java.io.InputStream;
import java.util.List;
import tools.jackson.databind.JsonNode;

/** The LinkedIn calls an upload makes, and the single calls of the post service. */
public interface LinkedInPublisher {
    FileTarget initImage(String ownerUrn, TokenSet tokens);

    FileTarget initDocument(String ownerUrn, TokenSet tokens);

    VideoTarget initVideo(String ownerUrn, long size, boolean cover, boolean captions, TokenSet tokens);

    /** Sends bytes to an upload address and returns the ETag LinkedIn answered with (null for none). mode: PART (a video part), FILE (an image or document), THUMBNAIL. */
    String put(String uploadUrl, InputStream bytes, long length, String mode, TokenSet tokens);

    /** Sends a captions file (SRT) to its address. */
    void putCaptions(String captionsUrl, InputStream srt, long length, TokenSet tokens);

    void finishVideo(String videoUrn, String uploadToken, List<String> etags, TokenSet tokens);

    /** WAITING_UPLOAD, PROCESSING, AVAILABLE or PROCESSING_FAILED. */
    String videoStatus(String videoUrn, TokenSet tokens);

    /** Makes the post and returns its URN (the x-restli-id header). Must never be repeated. */
    String createPost(JsonNode body, TokenSet tokens);

    JsonNode post(String postUrn, TokenSet tokens);

    void changePost(String postUrn, JsonNode set, TokenSet tokens);

    void deletePost(String postUrn, TokenSet tokens);
}
