package com.socialpublisher.cloud.impl.instagram;

import com.socialpublisher.cloud.api.PlatformCallException;
import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.instagram.ContainerStatus;
import com.socialpublisher.cloud.api.instagram.InstagramPublisher;
import com.socialpublisher.cloud.api.instagram.InstagramUploadData;
import com.socialpublisher.cloud.api.upload.PlatformUploader;
import com.socialpublisher.cloud.api.upload.StepResult;
import com.socialpublisher.cloud.api.upload.Upload;
import com.socialpublisher.cloud.api.upload.UploadContext;
import com.socialpublisher.cloud.api.upload.UploadResult;
import com.socialpublisher.cloud.api.upload.UploadStatus;
import com.socialpublisher.cloud.impl.client.PlatformClientFactory;
import com.socialpublisher.cloud.impl.config.UploadProperties;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Container, check, publish. Every call that gives something worth keeping saves it in instagram_upload before
 * the step returns, so a restarted server carries on from the row.
 */
@Component
public class InstagramUploader implements PlatformUploader {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final List<String> CAROUSEL_PARENT_FIELDS = List.of("caption", "collaborators", "location_id",
            "is_ai_generated");

    private final InstagramUploadRepository data;
    private final PlatformClientFactory clients;
    private final Duration check;

    public InstagramUploader(InstagramUploadRepository data, PlatformClientFactory clients,
                             UploadProperties properties) {
        this.data = data;
        this.clients = clients;
        this.check = Duration.ofSeconds(properties.checkSeconds());
    }

    @Override
    public PlatformType platform() {
        return PlatformType.INSTAGRAM;
    }

    @Override
    public StepResult step(Upload upload, UploadContext context) {
        InstagramPublisher client = clients.instagram(context.registration());
        InstagramUploadData row = data.find(upload.accountId(), upload.id())
                .orElse(InstagramUploadData.empty(upload.accountId(), upload.id()));
        String igUser = context.account().externalId();
        return switch (upload.status()) {
            case ACCEPTED -> accepted(upload, row, igUser, client, context);
            case PROCESSING -> processing(upload, row, igUser, client, context);
            case PUBLISHING -> publishing(row, igUser, client, context);
            default -> StepResult.now(upload.status());
        };
    }

    private StepResult accepted(Upload upload, InstagramUploadData row, String igUser, InstagramPublisher client,
                                UploadContext context) {
        if (row.containerId() != null) {
            return StepResult.now(UploadStatus.PROCESSING);
        }
        JsonNode request = upload.request();
        if (upload.postType() == com.socialpublisher.cloud.api.PostType.CAROUSEL) {
            JsonNode items = request.path("items");
            if (row.itemContainerIds().size() < items.size()) {
                // One item per step: a crash loses at most one container, and the rest are kept.
                Map<String, Object> fields = map(items.get(row.itemContainerIds().size()));
                fields.put("is_carousel_item", true);
                if (fields.containsKey("video_url")) {
                    fields.put("media_type", "VIDEO");
                }
                String id = client.createContainer(igUser, fields, context.tokens());
                List<String> ids = new ArrayList<>(row.itemContainerIds());
                ids.add(id);
                data.save(new InstagramUploadData(row.accountId(), row.uploadId(), null, ids, null, null));
                return ids.size() < items.size() ? StepResult.now(UploadStatus.ACCEPTED)
                        : StepResult.later(UploadStatus.PROCESSING, check);
            }
            return StepResult.later(UploadStatus.PROCESSING, check);
        }
        Map<String, Object> fields = map(request);
        switch (upload.postType()) {
            case REEL -> fields.put("media_type", "REELS");
            case STORY -> fields.put("media_type", "STORIES");
            default -> {
            }
        }
        String id = client.createContainer(igUser, fields, context.tokens());
        data.save(new InstagramUploadData(row.accountId(), row.uploadId(), id, row.itemContainerIds(), null, null));
        return StepResult.later(UploadStatus.PROCESSING, check);
    }

    private StepResult processing(Upload upload, InstagramUploadData row, String igUser, InstagramPublisher client,
                                  UploadContext context) {
        if (row.containerId() == null) {
            return carouselParent(upload, row, igUser, client, context);
        }
        ContainerStatus status = client.containerStatus(row.containerId(), context.tokens());
        if (status.finished()) {
            return StepResult.now(UploadStatus.PUBLISHING);
        }
        if (status.inProgress()) {
            return StepResult.later(UploadStatus.PROCESSING, check);
        }
        if (status.published()) {
            return StepResult.now(UploadStatus.PUBLISHING);
        }
        throw refused(status);
    }

    /** The parent is created only when every item is ready. */
    private StepResult carouselParent(Upload upload, InstagramUploadData row, String igUser,
                                      InstagramPublisher client, UploadContext context) {
        for (String item : row.itemContainerIds()) {
            ContainerStatus status = client.containerStatus(item, context.tokens());
            if (status.inProgress()) {
                return StepResult.later(UploadStatus.PROCESSING, check);
            }
            if (!status.finished()) {
                throw refused(status);
            }
        }
        Map<String, Object> fields = new LinkedHashMap<>();
        for (String name : CAROUSEL_PARENT_FIELDS) {
            if (upload.request().has(name)) {
                fields.put(name, JSON.convertValue(upload.request().get(name), Object.class));
            }
        }
        fields.put("media_type", "CAROUSEL");
        fields.put("children", row.itemContainerIds());
        String id = client.createContainer(igUser, fields, context.tokens());
        data.save(new InstagramUploadData(row.accountId(), row.uploadId(), id, row.itemContainerIds(), null, null));
        return StepResult.later(UploadStatus.PROCESSING, check);
    }

    private StepResult publishing(InstagramUploadData row, String igUser, InstagramPublisher client,
                                  UploadContext context) {
        String mediaId = row.mediaId();
        if (mediaId == null) {
            // After a crash the post may already exist: ask first, and never publish a container twice.
            ContainerStatus status = client.containerStatus(row.containerId(), context.tokens());
            if (status.published()) {
                return StepResult.published();
            }
            if (!status.finished()) {
                throw refused(status);
            }
            mediaId = client.publish(igUser, row.containerId(), context.tokens());
            row = data.save(new InstagramUploadData(row.accountId(), row.uploadId(), row.containerId(),
                    row.itemContainerIds(), mediaId, null));
        }
        JsonNode media = client.media(mediaId, context.tokens());
        String permalink = media.path("permalink").isString() ? media.path("permalink").asString() : null;
        data.save(new InstagramUploadData(row.accountId(), row.uploadId(), row.containerId(), row.itemContainerIds(),
                mediaId, permalink));
        return StepResult.published();
    }

    @Override
    public Optional<UploadResult> result(Upload upload) {
        return data.find(upload.accountId(), upload.id())
                .map(row -> new UploadResult(row.mediaId(), row.permalink()));
    }

    private static PlatformCallException refused(ContainerStatus status) {
        String why = status.detail() == null || status.detail().isBlank() ? "Instagram could not process the file"
                : status.detail();
        return new PlatformCallException("Instagram container " + status.code(), null, 400, null,
                why + " (" + status.code() + ")", false);
    }

    private static Map<String, Object> map(JsonNode node) {
        Map<String, Object> fields = new LinkedHashMap<>();
        node.forEachEntry((name, value) -> fields.put(name, JSON.convertValue(value, Object.class)));
        return fields;
    }
}
