package com.socialpublisher.cloud.rest.youtube;

import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.PostType;
import com.socialpublisher.cloud.api.upload.UploadService;
import com.socialpublisher.cloud.api.youtube.YouTubePostService;
import com.socialpublisher.cloud.rest.base.api.YouTubeApi;
import com.socialpublisher.cloud.rest.base.model.UploadAccepted;
import com.socialpublisher.cloud.rest.base.model.YouTubeChangeRequest;
import com.socialpublisher.cloud.rest.base.model.YouTubeVideoRequest;
import com.socialpublisher.cloud.rest.upload.UploadModels;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

@RestController
public class YouTubeController implements YouTubeApi {
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final UploadService uploads;
    private final YouTubePostService posts;

    public YouTubeController(UploadService uploads, YouTubePostService posts) {
        this.uploads = uploads;
        this.posts = posts;
    }

    @Override
    public ResponseEntity<UploadAccepted> postYouTubeVideo(UUID id, YouTubeVideoRequest body,
                                                           Boolean notifySubscribers) {
        ObjectNode request = (ObjectNode) UploadModels.body(body);
        // The query parameter travels with the request; the uploader sends it to YouTube as a query parameter.
        request.put("notifySubscribers", notifySubscribers == null || notifySubscribers);
        return UploadModels.accepted(uploads.accept(id, PlatformType.YOUTUBE, PostType.VIDEO, request));
    }

    @Override
    @SuppressWarnings("unchecked")
    public ResponseEntity<Map<String, Object>> listYouTubeVideos(UUID id, Integer maxResults, String pageToken) {
        return ResponseEntity.ok(JSON.convertValue(posts.list(id, maxResults, pageToken), Map.class));
    }

    @Override
    @SuppressWarnings("unchecked")
    public ResponseEntity<Map<String, Object>> getYouTubeVideo(UUID id, String videoId) {
        return ResponseEntity.ok(JSON.convertValue(posts.get(id, videoId), Map.class));
    }

    @Override
    @SuppressWarnings("unchecked")
    public ResponseEntity<Map<String, Object>> changeYouTubeVideo(UUID id, String videoId,
                                                                  YouTubeChangeRequest body) {
        return ResponseEntity.ok(JSON.convertValue(posts.change(id, videoId, UploadModels.body(body)), Map.class));
    }

    @Override
    public ResponseEntity<Void> deleteYouTubeVideo(UUID id, String videoId) {
        posts.delete(id, videoId);
        return ResponseEntity.noContent().build();
    }
}
