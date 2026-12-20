package com.socialpublisher.cloud.impl.youtube;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.socialpublisher.cloud.api.Account;
import com.socialpublisher.cloud.api.InvalidRequestException;
import com.socialpublisher.cloud.api.PlatformCallException;
import com.socialpublisher.cloud.api.PlatformRegistration;
import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.PostType;
import com.socialpublisher.cloud.api.TokenSet;
import com.socialpublisher.cloud.api.upload.StepResult;
import com.socialpublisher.cloud.api.upload.Upload;
import com.socialpublisher.cloud.api.upload.UploadContext;
import com.socialpublisher.cloud.api.upload.UploadStatus;
import com.socialpublisher.cloud.api.youtube.ResumeState;
import com.socialpublisher.cloud.api.youtube.YouTubeStep;
import com.socialpublisher.cloud.api.youtube.YouTubeUploadData;
import com.socialpublisher.cloud.impl.client.PlatformClientFactory;
import com.socialpublisher.cloud.impl.client.YouTubeClient;
import com.socialpublisher.cloud.impl.config.UploadProperties;
import com.socialpublisher.cloud.impl.file.FileSource;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class YouTubeUploaderTest {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final long CHUNK = 262144L;
    private static final String VIDEO = "https://files.test/v.mp4";
    private static final String COVER = "https://files.test/c.png";

    private final YouTubeUploadRepository data = mock(YouTubeUploadRepository.class);
    private final PlatformClientFactory clients = mock(PlatformClientFactory.class);
    private final YouTubeClient client = mock(YouTubeClient.class);
    private final FileSource files = mock(FileSource.class);
    private final PlatformRegistration registration = new PlatformRegistration(UUID.randomUUID(),
            PlatformType.YOUTUBE, Map.of(), true, null, "https://x/cb", Instant.now(), Instant.now());
    private final UUID accountId = UUID.randomUUID();
    private final UUID uploadId = UUID.randomUUID();
    private final Account account = new Account(accountId, PlatformType.YOUTUBE, "chan", "u", "U", null, List.of(),
            Instant.now(), null, true, Instant.now(), Instant.now());
    private final TokenSet tokens = new TokenSet("tok", "r", Instant.now(), null, List.of());
    private final UploadContext context = new UploadContext(account, registration, tokens);
    // chunk_mb 0 is raised to the 256 KB minimum, so a small file still needs several pieces
    private final YouTubeUploader uploader = new YouTubeUploader(data, clients, files,
            new UploadProperties(null, 10, null, null, 0, null, null, null));

    YouTubeUploaderTest() {
        when(clients.youtube(registration)).thenReturn(client);
        when(data.save(any())).thenAnswer(call -> call.getArgument(0));
    }

    private Upload upload(UploadStatus status, String requestJson) {
        return new Upload(accountId, uploadId, PlatformType.YOUTUBE, PostType.VIDEO, JSON.readTree(requestJson),
                status, null, 0, Instant.now(), null, Instant.now(), Instant.now());
    }

    private void row(YouTubeStep step, String uploadUri, Long size, String videoId) {
        when(data.find(accountId, uploadId)).thenReturn(Optional.of(new YouTubeUploadData(accountId, uploadId, step,
                uploadUri, size, videoId, videoId == null ? null : "https://www.youtube.com/watch?v=" + videoId)));
    }

    private YouTubeUploadData saved() {
        ArgumentCaptor<YouTubeUploadData> saved = ArgumentCaptor.forClass(YouTubeUploadData.class);
        verify(data).save(saved.capture());
        return saved.getValue();
    }

    @Test
    void startSendsOnlyTheCallersFieldsWithoutOurTwoLinksAndTheNotifyFlag() {
        when(data.find(accountId, uploadId)).thenReturn(Optional.empty());
        when(files.info(VIDEO)).thenReturn(new FileSource.Info(600_000, "video/mp4"));
        when(client.start(any(), anyLong(), any(), anyBoolean(), any())).thenReturn("https://up/1");
        Upload upload = upload(UploadStatus.ACCEPTED, "{\"video_url\":\"" + VIDEO + "\",\"thumbnail_url\":\"" + COVER
                + "\",\"notifySubscribers\":true,\"snippet\":{\"title\":\"T\"},\"status\":{\"privacyStatus\":\"private\"}}");

        StepResult result = uploader.step(upload, context);

        ArgumentCaptor<JsonNode> body = ArgumentCaptor.forClass(JsonNode.class);
        verify(client).start(body.capture(), eq(600_000L), eq("video/mp4"), eq(true), eq(tokens));
        assertThat(body.getValue().propertyNames()).containsExactlyInAnyOrder("snippet", "status");
        assertThat(body.getValue().path("snippet").path("title").asString()).isEqualTo("T");
        assertThat(result.status()).isEqualTo(UploadStatus.PROCESSING);
        YouTubeUploadData stored = saved();
        assertThat(stored.uploadUri()).isEqualTo("https://up/1");
        assertThat(stored.fileSize()).isEqualTo(600_000L);
    }

    @Test
    void notifySubscribersDefaultsToFalse() {
        when(data.find(accountId, uploadId)).thenReturn(Optional.empty());
        when(files.info(VIDEO)).thenReturn(new FileSource.Info(10, "video/mp4"));
        when(client.start(any(), anyLong(), any(), anyBoolean(), any())).thenReturn("https://up/1");

        uploader.step(upload(UploadStatus.ACCEPTED, "{\"video_url\":\"" + VIDEO + "\",\"snippet\":{}}"), context);

        verify(client).start(any(), eq(10L), eq("video/mp4"), eq(false), eq(tokens));
    }

    @Test
    void emptyVideoFileIsRejectedBeforeAnythingIsSentToYouTube() {
        when(data.find(accountId, uploadId)).thenReturn(Optional.empty());
        when(files.info(VIDEO)).thenReturn(new FileSource.Info(0, "video/mp4"));

        assertThatThrownBy(() -> uploader.step(upload(UploadStatus.ACCEPTED, "{\"video_url\":\"" + VIDEO + "\"}"),
                context)).isInstanceOf(InvalidRequestException.class);
        verify(client, never()).start(any(), anyLong(), any(), anyBoolean(), any());
    }

    @Test
    void firstPieceIsOneChunkFromByteZero() throws Exception {
        row(YouTubeStep.SEND, "https://up/1", 600_000L, null);
        when(client.received("https://up/1", 600_000L, tokens)).thenReturn(new ResumeState(0, null));
        InputStream bytes = new ByteArrayInputStream(new byte[1]);
        when(files.open(VIDEO, 0, CHUNK - 1)).thenReturn(bytes);
        when(client.send(any(), any(), anyLong(), anyLong(), anyLong(), any())).thenReturn(new ResumeState(CHUNK, null));

        StepResult result = uploader.step(upload(UploadStatus.PROCESSING, "{\"video_url\":\"" + VIDEO + "\"}"), context);

        verify(client).send("https://up/1", bytes, 0, CHUNK - 1, 600_000L, tokens);
        assertThat(result.status()).isEqualTo(UploadStatus.PROCESSING);
        verify(data, never()).save(any());
    }

    @Test
    void sendResumesFromTheByteYouTubeReportsNotFromWhatWeSentLast() {
        row(YouTubeStep.SEND, "https://up/1", 600_000L, null);
        when(client.received("https://up/1", 600_000L, tokens)).thenReturn(new ResumeState(CHUNK, null));
        InputStream bytes = new ByteArrayInputStream(new byte[1]);
        when(files.open(VIDEO, CHUNK, 2 * CHUNK - 1)).thenReturn(bytes);
        when(client.send(any(), any(), anyLong(), anyLong(), anyLong(), any()))
                .thenReturn(new ResumeState(2 * CHUNK, null));

        uploader.step(upload(UploadStatus.PROCESSING, "{\"video_url\":\"" + VIDEO + "\"}"), context);

        verify(files).open(VIDEO, CHUNK, 2 * CHUNK - 1);
        verify(client).send("https://up/1", bytes, CHUNK, 2 * CHUNK - 1, 600_000L, tokens);
    }

    @Test
    void lastPieceEndsAtTheLastByteOfTheFile() {
        row(YouTubeStep.SEND, "https://up/1", 600_000L, null);
        when(client.received("https://up/1", 600_000L, tokens)).thenReturn(new ResumeState(2 * CHUNK, null));
        InputStream bytes = new ByteArrayInputStream(new byte[1]);
        when(files.open(VIDEO, 2 * CHUNK, 599_999L)).thenReturn(bytes);
        when(client.send(any(), any(), anyLong(), anyLong(), anyLong(), any()))
                .thenReturn(new ResumeState(600_000L, "vid1"));

        StepResult result = uploader.step(upload(UploadStatus.PROCESSING, "{\"video_url\":\"" + VIDEO + "\"}"), context);

        verify(client).send("https://up/1", bytes, 2 * CHUNK, 599_999L, 600_000L, tokens);
        assertThat(result.status()).isEqualTo(UploadStatus.PUBLISHED);
        YouTubeUploadData stored = saved();
        assertThat(stored.videoId()).isEqualTo("vid1");
        assertThat(stored.permalink()).isEqualTo("https://www.youtube.com/watch?v=vid1");
    }

    @Test
    void finishedUploadAnsweredAgainGivesTheSameVideoWithoutSendingBytes() {
        row(YouTubeStep.SEND, "https://up/1", 600_000L, null);
        when(client.received("https://up/1", 600_000L, tokens)).thenReturn(new ResumeState(600_000L, "vid1"));

        StepResult result = uploader.step(upload(UploadStatus.PROCESSING, "{\"video_url\":\"" + VIDEO + "\"}"), context);

        assertThat(result.status()).isEqualTo(UploadStatus.PUBLISHED);
        assertThat(saved().videoId()).isEqualTo("vid1");
        verify(client, never()).send(any(), any(), anyLong(), anyLong(), anyLong(), any());
        verify(files, never()).open(any(), anyLong(), anyLong());
    }

    @Test
    void withACoverTheUploadWaitsForProcessingBeforeFinishing() {
        row(YouTubeStep.SEND, "https://up/1", 600_000L, null);
        when(client.received("https://up/1", 600_000L, tokens)).thenReturn(new ResumeState(600_000L, "vid1"));

        StepResult result = uploader.step(upload(UploadStatus.PROCESSING,
                "{\"video_url\":\"" + VIDEO + "\",\"thumbnail_url\":\"" + COVER + "\"}"), context);

        assertThat(result.status()).isEqualTo(UploadStatus.PROCESSING);
        assertThat(result.nextIn()).isEqualTo(Duration.ofSeconds(10));
        assertThat(saved().step()).isEqualTo(YouTubeStep.PROCESSING);
    }

    @Test
    void coverIsNotSetBeforeYouTubeSaysSucceeded() {
        row(YouTubeStep.PROCESSING, "https://up/1", 600_000L, "vid1");
        when(client.video("vid1", tokens)).thenReturn(JSON.readTree(
                "{\"processingDetails\":{\"processingStatus\":\"processing\"},\"status\":{\"uploadStatus\":\"uploaded\"}}"));

        StepResult result = uploader.step(upload(UploadStatus.PROCESSING, "{\"thumbnail_url\":\"" + COVER + "\"}"),
                context);

        assertThat(result.status()).isEqualTo(UploadStatus.PROCESSING);
        assertThat(result.nextIn()).isEqualTo(Duration.ofSeconds(10));
        verify(data, never()).save(any());
        verify(client, never()).setCover(any(), any(), anyLong(), any(), any());
    }

    @Test
    void succeededProcessingMovesToTheCoverStep() {
        row(YouTubeStep.PROCESSING, "https://up/1", 600_000L, "vid1");
        when(client.video("vid1", tokens)).thenReturn(JSON.readTree(
                "{\"processingDetails\":{\"processingStatus\":\"succeeded\"}}"));

        StepResult result = uploader.step(upload(UploadStatus.PROCESSING, "{\"thumbnail_url\":\"" + COVER + "\"}"),
                context);

        assertThat(result.status()).isEqualTo(UploadStatus.PROCESSING);
        assertThat(saved().step()).isEqualTo(YouTubeStep.COVER);
    }

    @Test
    void failedProcessingFailsTheUploadWithYouTubesReason() {
        row(YouTubeStep.PROCESSING, "https://up/1", 600_000L, "vid1");
        when(client.video("vid1", tokens)).thenReturn(JSON.readTree(
                "{\"processingDetails\":{\"processingStatus\":\"failed\"},\"status\":{\"failureReason\":\"codec\"}}"));

        assertThatThrownBy(() -> uploader.step(upload(UploadStatus.PROCESSING,
                "{\"thumbnail_url\":\"" + COVER + "\"}"), context)).isInstanceOfSatisfying(
                PlatformCallException.class, e -> {
                    assertThat(e.userMessage()).contains("codec");
                    assertThat(e.retryable()).isFalse();
                });
    }

    @Test
    void coverIsSetFromTheWholeCoverFileAfterProcessingSucceeded() throws Exception {
        row(YouTubeStep.COVER, "https://up/1", 600_000L, "vid1");
        when(files.info(COVER)).thenReturn(new FileSource.Info(2048, "image/png"));
        InputStream image = new ByteArrayInputStream(new byte[1]);
        when(files.open(COVER, 0, 2047)).thenReturn(image);

        StepResult result = uploader.step(upload(UploadStatus.PROCESSING, "{\"thumbnail_url\":\"" + COVER + "\"}"),
                context);

        verify(client).setCover("vid1", image, 2048, "image/png", tokens);
        assertThat(result.status()).isEqualTo(UploadStatus.PUBLISHED);
    }

    @Test
    void coverFailureKeepsThePostIdOfTheUploadedVideo() {
        row(YouTubeStep.COVER, "https://up/1", 600_000L, "vid1");
        when(files.info(COVER)).thenReturn(new FileSource.Info(2048, "image/png"));
        when(files.open(COVER, 0, 2047)).thenReturn(new ByteArrayInputStream(new byte[1]));
        org.mockito.Mockito.doThrow(new PlatformCallException("bad cover", null, 400, null, "Bad cover", false))
                .when(client).setCover(any(), any(), anyLong(), any(), any());
        Upload upload = upload(UploadStatus.PROCESSING, "{\"thumbnail_url\":\"" + COVER + "\"}");

        assertThatThrownBy(() -> uploader.step(upload, context)).isInstanceOf(PlatformCallException.class);

        verify(data, never()).save(any());
        assertThat(uploader.result(upload)).hasValueSatisfying(r -> {
            assertThat(r.postId()).isEqualTo("vid1");
            assertThat(r.permalink()).isEqualTo("https://www.youtube.com/watch?v=vid1");
        });
    }

    @Test
    void resultIsEmptyWhenNothingWasSaved() {
        when(data.find(accountId, uploadId)).thenReturn(Optional.empty());

        assertThat(uploader.result(upload(UploadStatus.ACCEPTED, "{}"))).isEmpty();
    }

    private static boolean anyBoolean() {
        return org.mockito.ArgumentMatchers.anyBoolean();
    }
}
