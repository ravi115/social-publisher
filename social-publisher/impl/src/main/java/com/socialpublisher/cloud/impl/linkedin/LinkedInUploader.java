package com.socialpublisher.cloud.impl.linkedin;

import com.socialpublisher.cloud.api.InvalidRequestException;
import com.socialpublisher.cloud.api.PlatformCallException;
import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.linkedin.FileTarget;
import com.socialpublisher.cloud.api.linkedin.LinkedInPublisher;
import com.socialpublisher.cloud.api.linkedin.LinkedInStep;
import com.socialpublisher.cloud.api.linkedin.LinkedInUploadData;
import com.socialpublisher.cloud.api.linkedin.Part;
import com.socialpublisher.cloud.api.linkedin.UploadFile;
import com.socialpublisher.cloud.api.linkedin.VideoTarget;
import com.socialpublisher.cloud.api.upload.PlatformUploader;
import com.socialpublisher.cloud.api.upload.StepResult;
import com.socialpublisher.cloud.api.upload.Upload;
import com.socialpublisher.cloud.api.upload.UploadContext;
import com.socialpublisher.cloud.api.upload.UploadResult;
import com.socialpublisher.cloud.api.upload.UploadStatus;
import com.socialpublisher.cloud.impl.client.PlatformClientFactory;
import com.socialpublisher.cloud.impl.config.UploadProperties;
import com.socialpublisher.cloud.impl.file.FileSource;
import java.io.IOException;
import java.io.InputStream;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Files first (one piece of work per step, saved as it goes), then the post. The post call is made once: it
 * is marked POSTING before it goes out, and a row found in POSTING without a post ID is never sent again.
 */
@Component
public class LinkedInUploader implements PlatformUploader {
    static final String INTERRUPTED = "The upload was interrupted while posting, so we cannot tell whether "
            + "LinkedIn published it. It was not sent again. If it is not on the profile, send the request again.";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final LinkedInUploadRepository data;
    private final PlatformClientFactory clients;
    private final FileSource files;
    private final long chunk;
    private final Duration check;

    public LinkedInUploader(LinkedInUploadRepository data, PlatformClientFactory clients, FileSource files,
                            UploadProperties properties) {
        this.data = data;
        this.clients = clients;
        this.files = files;
        this.chunk = properties.chunkBytes();
        this.check = Duration.ofSeconds(properties.checkSeconds());
    }

    @Override
    public PlatformType platform() {
        return PlatformType.LINKEDIN;
    }

    @Override
    public StepResult step(Upload upload, UploadContext context) {
        LinkedInPublisher client = clients.linkedin(context.registration());
        LinkedInUploadData row = data.find(upload.accountId(), upload.id())
                .orElse(LinkedInUploadData.empty(upload.accountId(), upload.id()));
        String owner = "urn:li:person:" + context.account().externalId();
        return switch (upload.status()) {
            case ACCEPTED -> accepted(upload, row, owner, client, context);
            case PROCESSING -> processing(row, client, context);
            case PUBLISHING -> publishing(upload, row, owner, client, context);
            default -> StepResult.now(upload.status());
        };
    }

    // ---- ACCEPTED: list the files, ask LinkedIn for an address for each

    private StepResult accepted(Upload upload, LinkedInUploadData row, String owner, LinkedInPublisher client,
                                UploadContext context) {
        List<UploadFile> list = row.files().isEmpty() ? list(upload) : new ArrayList<>(row.files());
        if (list.isEmpty()) {
            data.save(row.with(LinkedInStep.POST));
            return StepResult.now(UploadStatus.PUBLISHING);
        }
        for (int i = 0; i < list.size(); i++) {
            UploadFile file = list.get(i);
            if (file.initialised()) {
                continue;
            }
            list.set(i, init(upload, file, owner, client, context));
            data.save(row.with(LinkedInStep.FILES).with(new ArrayList<>(list)));
            row = data.find(upload.accountId(), upload.id()).orElseThrow();
        }
        data.save(row.with(LinkedInStep.FILES).with(list));
        return StepResult.now(UploadStatus.PROCESSING);
    }

    private UploadFile init(Upload upload, UploadFile file, String owner, LinkedInPublisher client,
                            UploadContext context) {
        switch (file.kind()) {
            case "VIDEO" -> {
                JsonNode request = upload.request();
                String cover = text(request, "thumbnail_url");
                String captions = text(request, "captions_url");
                long size = files.size(file.url());
                VideoTarget target = client.initVideo(owner, size, cover != null, captions != null, context.tokens());
                return file.withVideo(target.urn(), size, target.uploadToken(), target.parts(),
                        target.thumbnailUrl(), target.captionsUrl()).withSources(cover, captions);
            }
            case "DOCUMENT" -> {
                FileTarget target = client.initDocument(owner, context.tokens());
                return file.withTarget(target.urn(), target.uploadUrl(), 0);
            }
            default -> {
                FileTarget target = client.initImage(owner, context.tokens());
                return file.withTarget(target.urn(), target.uploadUrl(), 0);
            }
        }
    }

    private static List<UploadFile> list(Upload upload) {
        JsonNode request = upload.request();
        List<UploadFile> list = new ArrayList<>();
        switch (upload.postType()) {
            case IMAGE -> request.path("images").forEach(i -> list.add(UploadFile.of("IMAGE",
                    i.path("image_url").asString())));
            case VIDEO -> list.add(UploadFile.of("VIDEO", request.path("video_url").asString()));
            case DOCUMENT -> list.add(UploadFile.of("DOCUMENT", request.path("document_url").asString()));
            case ARTICLE -> {
                String picture = text(request.path("article"), "thumbnail_url");
                if (picture != null) {
                    list.add(UploadFile.of("ARTICLE_IMAGE", picture));
                }
            }
            default -> {
            }
        }
        return list;
    }

    // ---- PROCESSING: send files, then wait for a video

    private StepResult processing(LinkedInUploadData row, LinkedInPublisher client, UploadContext context) {
        if (row.step() == LinkedInStep.WAIT) {
            return waiting(row, client, context);
        }
        List<UploadFile> list = new ArrayList<>(row.files());
        for (int i = 0; i < list.size(); i++) {
            UploadFile file = list.get(i);
            if (file.done()) {
                continue;
            }
            list.set(i, "VIDEO".equals(file.kind()) ? sendVideo(file, client, context) : sendWhole(file, client, context));
            data.save(row.with(list));
            return StepResult.now(UploadStatus.PROCESSING);
        }
        boolean video = list.stream().anyMatch(f -> "VIDEO".equals(f.kind()));
        data.save(row.with(video ? LinkedInStep.WAIT : LinkedInStep.POST));
        return video ? StepResult.later(UploadStatus.PROCESSING, check) : StepResult.now(UploadStatus.PUBLISHING);
    }

    /** An image, a document or an article picture: one request. */
    private UploadFile sendWhole(UploadFile file, LinkedInPublisher client, UploadContext context) {
        FileSource.Info info = files.info(file.url());
        send(file.url(), 0, info.size() - 1, file.uploadUrl(), "FILE", client, context);
        return file.with(true);
    }

    /** Parts up to the chunk size per step, then finish, then the cover and the captions. */
    private UploadFile sendVideo(UploadFile file, LinkedInPublisher client, UploadContext context) {
        List<Part> parts = new ArrayList<>(file.parts());
        long sent = 0;
        boolean sentAny = false;
        for (int i = 0; i < parts.size() && sent < chunk; i++) {
            Part part = parts.get(i);
            if (part.done()) {
                continue;
            }
            String etag = send(file.url(), part.firstByte(), part.lastByte(), part.url(), "PART", client, context);
            parts.set(i, part.withEtag(etag == null ? "" : etag));
            sent += part.lastByte() - part.firstByte() + 1;
            sentAny = true;
        }
        UploadFile next = file.withParts(parts);
        if (sentAny) {
            return next;
        }
        if (!file.finished()) {
            client.finishVideo(file.urn(), file.uploadToken(), parts.stream().map(Part::etag).toList(),
                    context.tokens());
            return next.withExtras(file.thumbnailDone(), file.captionsDone(), true);
        }
        if (file.thumbnailSource() != null && !file.thumbnailDone()) {
            FileSource.Info info = files.info(file.thumbnailSource());
            send(file.thumbnailSource(), 0, info.size() - 1, file.thumbnailUrl(), "THUMBNAIL", client, context);
            return next.withExtras(true, file.captionsDone(), true);
        }
        if (file.captionsSource() != null && !file.captionsDone()) {
            FileSource.Info info = files.info(file.captionsSource());
            try (InputStream in = files.open(file.captionsSource(), 0, info.size() - 1)) {
                client.putCaptions(file.captionsUrl(), in, info.size(), context.tokens());
            } catch (IOException e) {
                throw PlatformCallException.network("The captions file could not be read", e);
            }
            return next.withExtras(file.thumbnailDone(), true, true);
        }
        return next.with(true);
    }

    private String send(String source, long first, long last, String uploadUrl, String mode, LinkedInPublisher client,
                        UploadContext context) {
        try (InputStream in = files.open(source, first, last)) {
            return client.put(uploadUrl, in, last - first + 1, mode, context.tokens());
        } catch (IOException e) {
            throw PlatformCallException.network("A file could not be read", e);
        }
    }

    private StepResult waiting(LinkedInUploadData row, LinkedInPublisher client, UploadContext context) {
        for (UploadFile file : row.files()) {
            if (!"VIDEO".equals(file.kind())) {
                continue;
            }
            String status = client.videoStatus(file.urn(), context.tokens());
            if ("PROCESSING_FAILED".equals(status)) {
                throw new PlatformCallException("LinkedIn could not process the video", null, 400, null,
                        "LinkedIn could not process the video", false);
            }
            if (!"AVAILABLE".equals(status)) {
                return StepResult.later(UploadStatus.PROCESSING, check);
            }
        }
        data.save(row.with(LinkedInStep.POST));
        return StepResult.now(UploadStatus.PUBLISHING);
    }

    // ---- PUBLISHING: the one call that is never repeated

    private StepResult publishing(Upload upload, LinkedInUploadData row, String owner, LinkedInPublisher client,
                                  UploadContext context) {
        if (row.postUrn() != null) {
            return StepResult.published();
        }
        if (row.step() == LinkedInStep.POSTING) {
            throw new InvalidRequestException(INTERRUPTED);
        }
        ObjectNode body = body(upload, row, owner);
        // Marked before the call goes out: whatever happens next, this call is never made a second time.
        data.save(row.with(LinkedInStep.POSTING));
        String urn;
        try {
            urn = client.createPost(body, context.tokens());
        } catch (PlatformCallException e) {
            if (e.platformStatus() >= 400 && e.platformStatus() < 500) {
                throw e;
            }
            throw new InvalidRequestException(INTERRUPTED);
        }
        data.save(row.with(LinkedInStep.POSTING).posted(urn, "https://www.linkedin.com/feed/update/" + urn));
        return StepResult.published();
    }

    /** The caller's body with the author set, the file links replaced by the file IDs, and no *_url left. */
    static ObjectNode body(Upload upload, LinkedInUploadData row, String owner) {
        ObjectNode body = (ObjectNode) upload.request().deepCopy();
        body.put("author", owner);
        body.put("lifecycleState", "PUBLISHED");
        List<UploadFile> list = row.files();
        switch (upload.postType()) {
            case IMAGE -> {
                JsonNode images = body.remove("images");
                ObjectNode content = body.putObject("content");
                if (list.size() == 1) {
                    ObjectNode media = content.putObject("media");
                    media.put("id", list.get(0).urn());
                    copy(images.get(0), media, "altText");
                } else {
                    var array = content.putObject("multiImage").putArray("images");
                    for (int i = 0; i < list.size(); i++) {
                        ObjectNode image = array.addObject();
                        image.put("id", list.get(i).urn());
                        copy(images.get(i), image, "altText");
                    }
                }
            }
            case VIDEO -> {
                ObjectNode media = body.putObject("content").putObject("media");
                media.put("id", list.get(0).urn());
                copy(body, media, "title");
                body.remove("title");
            }
            case DOCUMENT -> {
                ObjectNode media = body.putObject("content").putObject("media");
                media.put("id", list.get(0).urn());
                copy(body, media, "title");
                body.remove("title");
            }
            case ARTICLE -> {
                ObjectNode article = (ObjectNode) body.remove("article");
                if (!list.isEmpty()) {
                    article.put("thumbnail", list.get(0).urn());
                }
                body.putObject("content").set("article", article);
            }
            case POLL -> body.putObject("content").set("poll", body.remove("poll"));
            default -> {
            }
        }
        body.propertyNames().stream().filter(n -> n.endsWith("_url")).toList().forEach(body::remove);
        removeUrls(body);
        return body;
    }

    private static void removeUrls(JsonNode node) {
        if (node instanceof ObjectNode object) {
            object.propertyNames().stream().filter(n -> n.endsWith("_url")).toList().forEach(object::remove);
            object.forEach(LinkedInUploader::removeUrls);
        } else if (node.isArray()) {
            node.forEach(LinkedInUploader::removeUrls);
        }
    }

    private static void copy(JsonNode from, ObjectNode to, String field) {
        if (from != null && from.has(field)) {
            to.set(field, from.get(field));
        }
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isString() && !value.asString().isBlank() ? value.asString() : null;
    }

    @Override
    public Optional<UploadResult> result(Upload upload) {
        return data.find(upload.accountId(), upload.id()).map(row -> new UploadResult(row.postUrn(), row.permalink()));
    }
}
