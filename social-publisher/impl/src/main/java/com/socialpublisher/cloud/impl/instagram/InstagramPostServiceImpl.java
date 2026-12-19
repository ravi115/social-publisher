package com.socialpublisher.cloud.impl.instagram;

import com.socialpublisher.cloud.api.instagram.InstagramPostService;
import com.socialpublisher.cloud.api.upload.UploadContext;
import com.socialpublisher.cloud.impl.client.PlatformClientFactory;
import com.socialpublisher.cloud.impl.upload.UploadContexts;
import java.util.UUID;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

@Service
public class InstagramPostServiceImpl implements InstagramPostService {
    private final UploadContexts contexts;
    private final PlatformClientFactory clients;

    public InstagramPostServiceImpl(UploadContexts contexts, PlatformClientFactory clients) {
        this.contexts = contexts;
        this.clients = clients;
    }

    @Override
    public JsonNode list(UUID accountId, Integer limit, String after) {
        UploadContext c = contexts.load(accountId);
        return clients.instagram(c.registration()).recentMedia(c.account().externalId(), limit, after, c.tokens());
    }

    @Override
    public JsonNode get(UUID accountId, String postId) {
        UploadContext c = contexts.load(accountId);
        return clients.instagram(c.registration()).media(postId, c.tokens());
    }
}
