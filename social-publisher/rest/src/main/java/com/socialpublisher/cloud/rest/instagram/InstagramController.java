package com.socialpublisher.cloud.rest.instagram;

import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.PostType;
import com.socialpublisher.cloud.api.instagram.InstagramPostService;
import com.socialpublisher.cloud.api.upload.UploadService;
import com.socialpublisher.cloud.rest.base.api.InstagramApi;
import com.socialpublisher.cloud.rest.base.model.InstagramCarouselRequest;
import com.socialpublisher.cloud.rest.base.model.InstagramImageRequest;
import com.socialpublisher.cloud.rest.base.model.InstagramReelRequest;
import com.socialpublisher.cloud.rest.base.model.InstagramStoryRequest;
import com.socialpublisher.cloud.rest.base.model.UploadAccepted;
import com.socialpublisher.cloud.rest.upload.UploadModels;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.json.JsonMapper;

@RestController
public class InstagramController implements InstagramApi {
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final UploadService uploads;
    private final InstagramPostService posts;

    public InstagramController(UploadService uploads, InstagramPostService posts) {
        this.uploads = uploads;
        this.posts = posts;
    }

    @Override
    public ResponseEntity<UploadAccepted> postInstagramReel(UUID id, InstagramReelRequest body) {
        return accept(id, PostType.REEL, body);
    }

    @Override
    public ResponseEntity<UploadAccepted> postInstagramImage(UUID id, InstagramImageRequest body) {
        return accept(id, PostType.IMAGE, body);
    }

    @Override
    public ResponseEntity<UploadAccepted> postInstagramStory(UUID id, InstagramStoryRequest body) {
        return accept(id, PostType.STORY, body);
    }

    @Override
    public ResponseEntity<UploadAccepted> postInstagramCarousel(UUID id, InstagramCarouselRequest body) {
        return accept(id, PostType.CAROUSEL, body);
    }

    @Override
    @SuppressWarnings("unchecked")
    public ResponseEntity<Map<String, Object>> listInstagramPosts(UUID id, Integer limit, String after) {
        return ResponseEntity.ok(JSON.convertValue(posts.list(id, limit, after), Map.class));
    }

    @Override
    @SuppressWarnings("unchecked")
    public ResponseEntity<Map<String, Object>> getInstagramPost(UUID id, String postId) {
        return ResponseEntity.ok(JSON.convertValue(posts.get(id, postId), Map.class));
    }

    private ResponseEntity<UploadAccepted> accept(UUID id, PostType type, Object body) {
        return UploadModels.accepted(uploads.accept(id, PlatformType.INSTAGRAM, type, UploadModels.body(body)));
    }
}
