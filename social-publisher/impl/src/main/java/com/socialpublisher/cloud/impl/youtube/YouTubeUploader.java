package com.socialpublisher.cloud.impl.youtube;

import com.socialpublisher.cloud.api.PlatformCallException;
import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.InvalidRequestException;
import com.socialpublisher.cloud.api.upload.PlatformUploader;
import com.socialpublisher.cloud.api.upload.StepResult;
import com.socialpublisher.cloud.api.upload.Upload;
import com.socialpublisher.cloud.api.upload.UploadContext;
import com.socialpublisher.cloud.api.upload.UploadResult;
import com.socialpublisher.cloud.api.upload.UploadStatus;
import com.socialpublisher.cloud.api.youtube.ResumeState;
import com.socialpublisher.cloud.api.youtube.YouTubePublisher;
import com.socialpublisher.cloud.api.youtube.YouTubeStep;
import com.socialpublisher.cloud.api.youtube.YouTubeUploadData;
import com.socialpublisher.cloud.impl.client.PlatformClientFactory;
import com.socialpublisher.cloud.impl.config.UploadProperties;
import com.socialpublisher.cloud.impl.file.FileSource;
import java.io.IOException;
import java.io.InputStream;
import java.time.Duration;
import java.util.Optional;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/** Start, send one piece per step (resuming from the byte YouTube has), wait for processing if a cover is asked. */
@Component
public class YouTubeUploader implements PlatformUploader {
    private final YouTubeUploadRepository data;
    private final PlatformClientFactory clients;
    private final FileSource files;
    private final long chunk;
    private final Duration check;

    public YouTubeUploader(YouTubeUploadRepository data, PlatformClientFactory clients, FileSource files,
                           UploadProperties properties) {
        this.data = data;
        this.clients = clients;
        this.files = files;
        this.chunk = properties.chunkBytes();
        this.check = Duration.ofSeconds(properties.checkSeconds());
    }

    @Override
    public PlatformType platform() {
        return PlatformType.YOUTUBE;
    }

    @Override
    public StepResult step(Upload upload, UploadContext context) {
        YouTubePublisher client = clients.youtube(context.registration());
        YouTubeUploadData row = data.find(upload.accountId(), upload.id())
                .orElse(YouTubeUploadData.empty(upload.accountId(), upload.id()));
        if (row.uploadUri() == null) {
            return start(upload, row, client, context);
        }
        return switch (row.step()) {
            case SEND -> send(upload, row, client, context);
            case PROCESSING -> processing(upload, row, client, context);
            case COVER -> cover(upload, row, client, context);
        };
    }

    private StepResult start(Upload upload, YouTubeUploadData row, YouTubePublisher client, UploadContext context) {
        JsonNode request = upload.request();
        FileSource.Info file = files.info(request.path("video_url").asString());
        if (file.size() <= 0) {
            throw new InvalidRequestException("The video file is empty");
        }
        ObjectNode body = (ObjectNode) request.deepCopy();
        body.remove("video_url");
        body.remove("thumbnail_url");
        boolean notify = body.path("notifySubscribers").asBoolean(false);
        body.remove("notifySubscribers");
        String uri = client.start(body, file.size(), file.type(), notify, context.tokens());
        data.save(row.started(uri, file.size()));
        return StepResult.now(UploadStatus.PROCESSING);
    }

    private StepResult send(Upload upload, YouTubeUploadData row, YouTubePublisher client, UploadContext context) {
        long size = row.fileSize();
        ResumeState state = client.received(row.uploadUri(), size, context.tokens());
        if (!state.complete()) {
            long first = state.nextByte();
            long last = Math.min(first + chunk, size) - 1;
            try (InputStream bytes = files.open(upload.request().path("video_url").asString(), first, last)) {
                state = client.send(row.uploadUri(), bytes, first, last, size, context.tokens());
            } catch (IOException e) {
                throw PlatformCallException.network("The video file could not be read", e);
            }
        }
        if (!state.complete()) {
            return StepResult.now(UploadStatus.PROCESSING);
        }
        boolean cover = upload.request().path("thumbnail_url").isString();
        data.save(row.uploaded(state.videoId(), "https://www.youtube.com/watch?v=" + state.videoId(),
                cover ? YouTubeStep.PROCESSING : YouTubeStep.SEND));
        return cover ? StepResult.later(UploadStatus.PROCESSING, check) : StepResult.published();
    }

    private StepResult processing(Upload upload, YouTubeUploadData row, YouTubePublisher client,
                                  UploadContext context) {
        JsonNode video = client.video(row.videoId(), context.tokens());
        String processing = video.path("processingDetails").path("processingStatus").asString("");
        String uploaded = video.path("status").path("uploadStatus").asString("");
        if (processing.equals("failed") || processing.equals("terminated") || uploaded.equals("failed")
                || uploaded.equals("rejected")) {
            String reason = video.path("status").path("failureReason").asString(
                    video.path("status").path("rejectionReason").asString(
                            video.path("processingDetails").path("processingFailureReason").asString("")));
            throw new PlatformCallException("YouTube could not process the video", null, 400, null,
                    "YouTube could not process the video" + (reason.isBlank() ? "" : ": " + reason), false);
        }
        if (processing.equals("succeeded") || uploaded.equals("processed")) {
            data.save(row.with(YouTubeStep.COVER));
            return StepResult.now(UploadStatus.PROCESSING);
        }
        return StepResult.later(UploadStatus.PROCESSING, check);
    }

    private StepResult cover(Upload upload, YouTubeUploadData row, YouTubePublisher client, UploadContext context) {
        String url = upload.request().path("thumbnail_url").asString();
        FileSource.Info file = files.info(url);
        try (InputStream image = files.open(url, 0, file.size() - 1)) {
            client.setCover(row.videoId(), image, file.size(), file.type(), context.tokens());
        } catch (IOException e) {
            throw PlatformCallException.network("The cover file could not be read", e);
        }
        return StepResult.published();
    }

    @Override
    public Optional<UploadResult> result(Upload upload) {
        return data.find(upload.accountId(), upload.id()).map(row -> new UploadResult(row.videoId(), row.permalink()));
    }
}
