package com.socialpublisher.cloud.rest.linkedin;

import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.PostType;
import com.socialpublisher.cloud.api.linkedin.LinkedInPostService;
import com.socialpublisher.cloud.api.upload.UploadService;
import com.socialpublisher.cloud.rest.base.api.LinkedInApi;
import com.socialpublisher.cloud.rest.base.model.LinkedInArticleRequest;
import com.socialpublisher.cloud.rest.base.model.LinkedInChangeRequest;
import com.socialpublisher.cloud.rest.base.model.LinkedInDocumentRequest;
import com.socialpublisher.cloud.rest.base.model.LinkedInImagesRequest;
import com.socialpublisher.cloud.rest.base.model.LinkedInPollRequest;
import com.socialpublisher.cloud.rest.base.model.LinkedInReshareRequest;
import com.socialpublisher.cloud.rest.base.model.LinkedInTextRequest;
import com.socialpublisher.cloud.rest.base.model.LinkedInVideoRequest;
import com.socialpublisher.cloud.rest.base.model.UploadAccepted;
import com.socialpublisher.cloud.rest.upload.UploadModels;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.json.JsonMapper;

@RestController
public class LinkedInController implements LinkedInApi {
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final UploadService uploads;
    private final LinkedInPostService posts;

    public LinkedInController(UploadService uploads, LinkedInPostService posts) {
        this.uploads = uploads;
        this.posts = posts;
    }

    @Override
    public ResponseEntity<UploadAccepted> postLinkedInText(UUID id, LinkedInTextRequest body) {
        return accept(id, PostType.TEXT, body);
    }

    @Override
    public ResponseEntity<UploadAccepted> postLinkedInImages(UUID id, LinkedInImagesRequest body) {
        return accept(id, PostType.IMAGE, body);
    }

    @Override
    public ResponseEntity<UploadAccepted> postLinkedInVideo(UUID id, LinkedInVideoRequest body) {
        return accept(id, PostType.VIDEO, body);
    }

    @Override
    public ResponseEntity<UploadAccepted> postLinkedInDocument(UUID id, LinkedInDocumentRequest body) {
        return accept(id, PostType.DOCUMENT, body);
    }

    @Override
    public ResponseEntity<UploadAccepted> postLinkedInArticle(UUID id, LinkedInArticleRequest body) {
        return accept(id, PostType.ARTICLE, body);
    }

    @Override
    public ResponseEntity<UploadAccepted> postLinkedInPoll(UUID id, LinkedInPollRequest body) {
        return accept(id, PostType.POLL, body);
    }

    @Override
    public ResponseEntity<UploadAccepted> postLinkedInReshare(UUID id, LinkedInReshareRequest body) {
        return accept(id, PostType.RESHARE, body);
    }

    @Override
    @SuppressWarnings("unchecked")
    public ResponseEntity<Map<String, Object>> getLinkedInPost(UUID id, String postId) {
        return ResponseEntity.ok(JSON.convertValue(posts.get(id, postId), Map.class));
    }

    @Override
    public ResponseEntity<Void> changeLinkedInPost(UUID id, String postId, LinkedInChangeRequest body) {
        posts.change(id, postId, UploadModels.body(body));
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> deleteLinkedInPost(UUID id, String postId) {
        posts.delete(id, postId);
        return ResponseEntity.noContent().build();
    }

    private ResponseEntity<UploadAccepted> accept(UUID id, PostType type, Object body) {
        return UploadModels.accepted(uploads.accept(id, PlatformType.LINKEDIN, type, UploadModels.body(body)));
    }
}
