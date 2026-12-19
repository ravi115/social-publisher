package com.socialpublisher.cloud.impl.linkedin;

import com.socialpublisher.cloud.api.InvalidRequestException;
import com.socialpublisher.cloud.api.linkedin.LinkedInPostService;
import com.socialpublisher.cloud.api.upload.UploadContext;
import com.socialpublisher.cloud.impl.client.PlatformClientFactory;
import com.socialpublisher.cloud.impl.upload.UploadContexts;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

@Service
public class LinkedInPostServiceImpl implements LinkedInPostService {
    private static final List<String> CHANGEABLE = List.of("commentary", "contentCallToActionLabel",
            "contentLandingPage");
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final UploadContexts contexts;
    private final PlatformClientFactory clients;

    public LinkedInPostServiceImpl(UploadContexts contexts, PlatformClientFactory clients) {
        this.contexts = contexts;
        this.clients = clients;
    }

    @Override
    public JsonNode get(UUID accountId, String postId) {
        UploadContext c = contexts.load(accountId);
        return clients.linkedin(c.registration()).post(postId, c.tokens());
    }

    @Override
    public void change(UUID accountId, String postId, JsonNode body) {
        ObjectNode set = JSON.createObjectNode();
        for (String field : CHANGEABLE) {
            if (body.has(field)) {
                set.set(field, body.get(field));
            }
        }
        if (set.isEmpty()) {
            throw new InvalidRequestException("Send 'commentary', 'contentCallToActionLabel' or 'contentLandingPage'");
        }
        UploadContext c = contexts.load(accountId);
        clients.linkedin(c.registration()).changePost(postId, set, c.tokens());
    }

    @Override
    public void delete(UUID accountId, String postId) {
        UploadContext c = contexts.load(accountId);
        clients.linkedin(c.registration()).deletePost(postId, c.tokens());
    }
}
