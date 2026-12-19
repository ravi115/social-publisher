package com.socialpublisher.cloud.impl.youtube;

import com.socialpublisher.cloud.api.NotFoundException;
import com.socialpublisher.cloud.api.upload.UploadContext;
import com.socialpublisher.cloud.api.youtube.YouTubePostService;
import com.socialpublisher.cloud.impl.client.PlatformClientFactory;
import com.socialpublisher.cloud.impl.upload.UploadContexts;
import java.util.UUID;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

@Service
public class YouTubePostServiceImpl implements YouTubePostService {
    private final UploadContexts contexts;
    private final PlatformClientFactory clients;

    public YouTubePostServiceImpl(UploadContexts contexts, PlatformClientFactory clients) {
        this.contexts = contexts;
        this.clients = clients;
    }

    @Override
    public JsonNode list(UUID accountId, Integer maxResults, String pageToken) {
        UploadContext c = contexts.load(accountId);
        return clients.youtube(c.registration()).uploads(maxResults, pageToken, c.tokens());
    }

    @Override
    public JsonNode get(UUID accountId, String videoId) {
        UploadContext c = contexts.load(accountId);
        JsonNode video = clients.youtube(c.registration()).video(videoId, c.tokens());
        if (video.isMissingNode() || video.isNull()) {
            throw new NotFoundException("Video not found");
        }
        return video;
    }

    @Override
    public JsonNode change(UUID accountId, String videoId, JsonNode body) {
        UploadContext c = contexts.load(accountId);
        return clients.youtube(c.registration()).update(videoId, body, c.tokens());
    }

    @Override
    public void delete(UUID accountId, String videoId) {
        UploadContext c = contexts.load(accountId);
        clients.youtube(c.registration()).delete(videoId, c.tokens());
    }
}
