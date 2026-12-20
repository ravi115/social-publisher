package com.socialpublisher.cloud.impl.linkedin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.socialpublisher.cloud.api.Account;
import com.socialpublisher.cloud.api.InvalidRequestException;
import com.socialpublisher.cloud.api.PlatformCallException;
import com.socialpublisher.cloud.api.PlatformRegistration;
import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.PostType;
import com.socialpublisher.cloud.api.TokenSet;
import com.socialpublisher.cloud.api.linkedin.FileTarget;
import com.socialpublisher.cloud.api.linkedin.LinkedInStep;
import com.socialpublisher.cloud.api.linkedin.LinkedInUploadData;
import com.socialpublisher.cloud.api.linkedin.Part;
import com.socialpublisher.cloud.api.linkedin.UploadFile;
import com.socialpublisher.cloud.api.linkedin.VideoTarget;
import com.socialpublisher.cloud.api.upload.StepResult;
import com.socialpublisher.cloud.api.upload.Upload;
import com.socialpublisher.cloud.api.upload.UploadContext;
import com.socialpublisher.cloud.api.upload.UploadStatus;
import com.socialpublisher.cloud.impl.client.LinkedInClient;
import com.socialpublisher.cloud.impl.client.PlatformClientFactory;
import com.socialpublisher.cloud.impl.config.UploadProperties;
import com.socialpublisher.cloud.impl.file.FileSource;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class LinkedInUploaderTest {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String VIDEO = "https://files.test/v.mp4";
    private static final String IMAGE = "https://files.test/i.png";

    private final LinkedInUploadRepository data = mock(LinkedInUploadRepository.class);
    private final PlatformClientFactory clients = mock(PlatformClientFactory.class);
    private final LinkedInClient client = mock(LinkedInClient.class);
    private final FileSource files = mock(FileSource.class);
    private final PlatformRegistration registration = new PlatformRegistration(UUID.randomUUID(),
            PlatformType.LINKEDIN, Map.of(), true, null, "https://x/cb", Instant.now(), Instant.now());
    private final UUID accountId = UUID.randomUUID();
    private final UUID uploadId = UUID.randomUUID();
    private final Account account = new Account(accountId, PlatformType.LINKEDIN, "me", "u", "U", null, List.of(),
            Instant.now(), null, true, Instant.now(), Instant.now());
    private final TokenSet tokens = new TokenSet("tok", "r", Instant.now(), null, List.of());
    private final UploadContext context = new UploadContext(account, registration, tokens);
    private final LinkedInUploader uploader = new LinkedInUploader(data, clients, files,
            new UploadProperties(null, 10, null, null, 0, null, null, null));
    /** What the repository holds, so a step sees what the one before it saved. */
    private final Map<UUID, LinkedInUploadData> table = new HashMap<>();

    LinkedInUploaderTest() {
        when(clients.linkedin(registration)).thenReturn(client);
        when(data.find(any(), any())).thenAnswer(call -> Optional.ofNullable(table.get(call.<UUID>getArgument(1))));
        when(data.save(any())).thenAnswer(call -> {
            LinkedInUploadData row = call.getArgument(0);
            table.put(row.uploadId(), row);
            return row;
        });
        when(files.open(anyString(), anyLong(), anyLong())).thenAnswer(call -> new ByteArrayInputStream(new byte[1]));
    }

    private Upload upload(PostType type, UploadStatus status, String requestJson) {
        return new Upload(accountId, uploadId, PlatformType.LINKEDIN, type, JSON.readTree(requestJson), status, null,
                0, Instant.now(), null, Instant.now(), Instant.now());
    }

    private void store(LinkedInStep step, List<UploadFile> list, String postUrn) {
        table.put(uploadId, new LinkedInUploadData(accountId, uploadId, step, list, postUrn, null));
    }

    private static UploadFile video(List<Part> parts) {
        return UploadFile.of("VIDEO", VIDEO).withVideo("urn:li:video:1", 300_000, "token", parts, null, null)
                .withSources(null, null);
    }

    private static List<Part> parts() {
        return List.of(new Part(0, 99_999, "https://put/0", null), new Part(100_000, 199_999, "https://put/1", null),
                new Part(200_000, 299_999, "https://put/2", null));
    }

    @Test
    void imagesAreListedAndEachGetsAnAddressSavedBeforeMovingOn() {
        when(client.initImage("urn:li:person:me", tokens)).thenReturn(new FileTarget("urn:li:image:1", "https://put/i1"))
                .thenReturn(new FileTarget("urn:li:image:2", "https://put/i2"));
        Upload upload = upload(PostType.IMAGE, UploadStatus.ACCEPTED,
                "{\"images\":[{\"image_url\":\"" + IMAGE + "\"},{\"image_url\":\"https://files.test/j.png\"}]}");

        StepResult result = uploader.step(upload, context);

        assertThat(result.status()).isEqualTo(UploadStatus.PROCESSING);
        List<UploadFile> saved = table.get(uploadId).files();
        assertThat(saved).extracting(UploadFile::urn).containsExactly("urn:li:image:1", "urn:li:image:2");
        assertThat(saved).extracting(UploadFile::uploadUrl).containsExactly("https://put/i1", "https://put/i2");
        assertThat(saved).extracting(UploadFile::url).containsExactly(IMAGE, "https://files.test/j.png");
    }

    @Test
    void restartAfterACrashAsksOnlyForTheAddressesThatAreMissing() {
        UploadFile first = UploadFile.of("IMAGE", IMAGE).withTarget("urn:li:image:1", "https://put/i1", 0);
        store(LinkedInStep.FILES, List.of(first, UploadFile.of("IMAGE", "https://files.test/j.png")), null);
        when(client.initImage("urn:li:person:me", tokens)).thenReturn(new FileTarget("urn:li:image:2", "https://put/i2"));

        uploader.step(upload(PostType.IMAGE, UploadStatus.ACCEPTED, "{}"), context);

        verify(client, times(1)).initImage(any(), any());
        assertThat(table.get(uploadId).files()).extracting(UploadFile::urn)
                .containsExactly("urn:li:image:1", "urn:li:image:2");
    }

    @Test
    void videoSizeComesFromTheFileAndItsPartsAreSaved() {
        when(files.size(VIDEO)).thenReturn(300_000L);
        when(client.initVideo("urn:li:person:me", 300_000L, false, false, tokens))
                .thenReturn(new VideoTarget("urn:li:video:1", "token", parts(), null, null));

        uploader.step(upload(PostType.VIDEO, UploadStatus.ACCEPTED, "{\"video_url\":\"" + VIDEO + "\"}"), context);

        UploadFile file = table.get(uploadId).files().get(0);
        assertThat(file.kind()).isEqualTo("VIDEO");
        assertThat(file.parts()).hasSize(3);
        assertThat(file.uploadToken()).isEqualTo("token");
        assertThat(file.size()).isEqualTo(300_000L);
    }

    @Test
    void videoCoverAndCaptionsAreAskedForWhenTheRequestHasThem() {
        when(files.size(VIDEO)).thenReturn(300_000L);
        when(client.initVideo(any(), anyLong(), anyBoolean(), anyBoolean(), any()))
                .thenReturn(new VideoTarget("urn:li:video:1", "token", parts(), "https://put/thumb", "https://put/cap"));

        uploader.step(upload(PostType.VIDEO, UploadStatus.ACCEPTED, "{\"video_url\":\"" + VIDEO
                + "\",\"thumbnail_url\":\"https://files.test/t.png\",\"captions_url\":\"https://files.test/c.srt\"}"),
                context);

        verify(client).initVideo("urn:li:person:me", 300_000L, true, true, tokens);
        UploadFile file = table.get(uploadId).files().get(0);
        assertThat(file.thumbnailSource()).isEqualTo("https://files.test/t.png");
        assertThat(file.captionsSource()).isEqualTo("https://files.test/c.srt");
    }

    @Test
    void textPostNeedsNoFilesAndGoesStraightToPublishing() {
        StepResult result = uploader.step(upload(PostType.TEXT, UploadStatus.ACCEPTED, "{\"commentary\":\"hi\"}"),
                context);

        assertThat(result.status()).isEqualTo(UploadStatus.PUBLISHING);
        assertThat(table.get(uploadId).step()).isEqualTo(LinkedInStep.POST);
    }

    @Test
    void imageIsSentWholeToItsAddressInOneRequest() {
        store(LinkedInStep.FILES, List.of(UploadFile.of("IMAGE", IMAGE).withTarget("urn:li:image:1", "https://put/i1", 0)),
                null);
        when(files.info(IMAGE)).thenReturn(new FileSource.Info(5000, "image/png"));

        StepResult result = uploader.step(upload(PostType.IMAGE, UploadStatus.PROCESSING, "{}"), context);

        verify(files).open(IMAGE, 0, 4999);
        verify(client).put(eq("https://put/i1"), any(InputStream.class), eq(5000L), eq("FILE"), eq(tokens));
        assertThat(table.get(uploadId).files().get(0).done()).isTrue();
        assertThat(result.status()).isEqualTo(UploadStatus.PROCESSING);
    }

    @Test
    void afterTheLastImageTheStepMovesToPublishing() {
        store(LinkedInStep.FILES, List.of(UploadFile.of("IMAGE", IMAGE).withTarget("urn:li:image:1", "https://put/i1", 0)
                .with(true)), null);

        StepResult result = uploader.step(upload(PostType.IMAGE, UploadStatus.PROCESSING, "{}"), context);

        assertThat(result.status()).isEqualTo(UploadStatus.PUBLISHING);
        assertThat(table.get(uploadId).step()).isEqualTo(LinkedInStep.POST);
    }

    @Test
    void everyPartsETagIsSavedAndPartsGoToTheirOwnAddresses() {
        store(LinkedInStep.FILES, List.of(video(parts())), null);
        when(client.put(anyString(), any(), anyLong(), eq("PART"), any())).thenReturn("e0", "e1", "e2");

        uploader.step(upload(PostType.VIDEO, UploadStatus.PROCESSING, "{\"video_url\":\"" + VIDEO + "\"}"), context);

        verify(files).open(VIDEO, 0, 99_999);
        verify(files).open(VIDEO, 100_000, 199_999);
        verify(files).open(VIDEO, 200_000, 299_999);
        verify(client).put(eq("https://put/1"), any(InputStream.class), eq(100_000L), eq("PART"), eq(tokens));
        assertThat(table.get(uploadId).files().get(0).parts()).extracting(Part::etag).containsExactly("e0", "e1", "e2");
    }

    @Test
    void restartSendsOnlyThePartsThatHaveNoETagYet() {
        List<Part> halfDone = List.of(new Part(0, 99_999, "https://put/0", "e0"),
                new Part(100_000, 199_999, "https://put/1", "e1"), new Part(200_000, 299_999, "https://put/2", null));
        store(LinkedInStep.FILES, List.of(video(halfDone)), null);
        when(client.put(anyString(), any(), anyLong(), eq("PART"), any())).thenReturn("e2");

        uploader.step(upload(PostType.VIDEO, UploadStatus.PROCESSING, "{\"video_url\":\"" + VIDEO + "\"}"), context);

        verify(client, times(1)).put(anyString(), any(), anyLong(), anyString(), any());
        verify(client).put(eq("https://put/2"), any(), eq(100_000L), eq("PART"), eq(tokens));
        verify(files, never()).open(VIDEO, 0, 99_999);
    }

    @Test
    void videoIsFinishedWithTheETagsInPartOrderOnceEveryPartIsSent() {
        List<Part> allSent = List.of(new Part(0, 99_999, "https://put/0", "e0"),
                new Part(100_000, 199_999, "https://put/1", "e1"), new Part(200_000, 299_999, "https://put/2", "e2"));
        store(LinkedInStep.FILES, List.of(video(allSent)), null);

        uploader.step(upload(PostType.VIDEO, UploadStatus.PROCESSING, "{\"video_url\":\"" + VIDEO + "\"}"), context);

        verify(client).finishVideo("urn:li:video:1", "token", List.of("e0", "e1", "e2"), tokens);
        assertThat(table.get(uploadId).files().get(0).finished()).isTrue();
    }

    @Test
    void videoWaitsUntilLinkedInSaysAvailable() {
        store(LinkedInStep.WAIT, List.of(video(parts()).with(true)), null);
        when(client.videoStatus("urn:li:video:1", tokens)).thenReturn("PROCESSING");

        StepResult waiting = uploader.step(upload(PostType.VIDEO, UploadStatus.PROCESSING, "{}"), context);

        assertThat(waiting.status()).isEqualTo(UploadStatus.PROCESSING);
        assertThat(waiting.nextIn()).isEqualTo(Duration.ofSeconds(10));
        assertThat(table.get(uploadId).step()).isEqualTo(LinkedInStep.WAIT);

        when(client.videoStatus("urn:li:video:1", tokens)).thenReturn("AVAILABLE");
        StepResult ready = uploader.step(upload(PostType.VIDEO, UploadStatus.PROCESSING, "{}"), context);

        assertThat(ready.status()).isEqualTo(UploadStatus.PUBLISHING);
        assertThat(table.get(uploadId).step()).isEqualTo(LinkedInStep.POST);
    }

    @Test
    void videoLinkedInCouldNotProcessFailsTheUpload() {
        store(LinkedInStep.WAIT, List.of(video(parts()).with(true)), null);
        when(client.videoStatus("urn:li:video:1", tokens)).thenReturn("PROCESSING_FAILED");

        assertThatThrownBy(() -> uploader.step(upload(PostType.VIDEO, UploadStatus.PROCESSING, "{}"), context))
                .isInstanceOfSatisfying(PlatformCallException.class, e -> assertThat(e.retryable()).isFalse());
    }

    @Test
    void postIsMarkedPostingBeforeTheCallGoesOutAndIsSavedWithItsLinkAfter() {
        store(LinkedInStep.POST, List.of(), null);
        when(client.createPost(any(), eq(tokens))).thenReturn("urn:li:share:9");

        StepResult result = uploader.step(upload(PostType.TEXT, UploadStatus.PUBLISHING, "{\"commentary\":\"hi\"}"),
                context);

        InOrder order = inOrder(data, client);
        ArgumentCaptor<LinkedInUploadData> marked = ArgumentCaptor.forClass(LinkedInUploadData.class);
        order.verify(data).save(marked.capture());
        order.verify(client).createPost(any(), eq(tokens));
        assertThat(marked.getValue().step()).isEqualTo(LinkedInStep.POSTING);
        assertThat(marked.getValue().postUrn()).isNull();
        assertThat(result.status()).isEqualTo(UploadStatus.PUBLISHED);
        assertThat(table.get(uploadId).postUrn()).isEqualTo("urn:li:share:9");
        assertThat(table.get(uploadId).permalink()).isEqualTo("https://www.linkedin.com/feed/update/urn:li:share:9");
    }

    @Test
    void rowFoundInPostingWithoutAPostIdEndsFailedWithTheInterruptedMessageAndSendsNothing() {
        store(LinkedInStep.POSTING, List.of(), null);

        assertThatThrownBy(() -> uploader.step(upload(PostType.TEXT, UploadStatus.PUBLISHING, "{\"commentary\":\"x\"}"),
                context)).isInstanceOf(InvalidRequestException.class).hasMessage(LinkedInUploader.INTERRUPTED);
        verify(client, never()).createPost(any(), any());
    }

    @Test
    void timeoutOrServerErrorOnThePostCallIsNotRepeatedAndEndsWithTheInterruptedMessage() {
        store(LinkedInStep.POST, List.of(), null);
        when(client.createPost(any(), any())).thenThrow(PlatformCallException.network("timeout", null));
        Upload upload = upload(PostType.TEXT, UploadStatus.PUBLISHING, "{\"commentary\":\"x\"}");

        assertThatThrownBy(() -> uploader.step(upload, context)).isInstanceOf(InvalidRequestException.class)
                .hasMessage(LinkedInUploader.INTERRUPTED);
        assertThat(table.get(uploadId).step()).isEqualTo(LinkedInStep.POSTING);

        // the next try, even after a restart, finds POSTING and does not call LinkedIn again
        assertThatThrownBy(() -> uploader.step(upload, context)).isInstanceOf(InvalidRequestException.class);
        verify(client, times(1)).createPost(any(), any());
    }

    @Test
    void serverErrorOnThePostCallIsAlsoNotRepeated() {
        store(LinkedInStep.POST, List.of(), null);
        when(client.createPost(any(), any())).thenThrow(
                new PlatformCallException("down", null, 503, null, "Unavailable", false));

        assertThatThrownBy(() -> uploader.step(upload(PostType.TEXT, UploadStatus.PUBLISHING, "{\"commentary\":\"x\"}"),
                context)).isInstanceOf(InvalidRequestException.class).hasMessage(LinkedInUploader.INTERRUPTED);
    }

    @Test
    void clientErrorOnThePostCallIsReportedAsLinkedInsOwnError() {
        store(LinkedInStep.POST, List.of(), null);
        when(client.createPost(any(), any())).thenThrow(
                new PlatformCallException("bad", null, 422, null, "Invalid post", false));

        assertThatThrownBy(() -> uploader.step(upload(PostType.TEXT, UploadStatus.PUBLISHING, "{\"commentary\":\"x\"}"),
                context)).isInstanceOfSatisfying(PlatformCallException.class,
                e -> assertThat(e.platformStatus()).isEqualTo(422));
    }

    @Test
    void rowThatAlreadyHasAPostIdEndsPublishedWithoutCallingLinkedIn() {
        store(LinkedInStep.POSTING, List.of(), "urn:li:share:9");

        StepResult result = uploader.step(upload(PostType.TEXT, UploadStatus.PUBLISHING, "{}"), context);

        assertThat(result.status()).isEqualTo(UploadStatus.PUBLISHED);
        verify(client, never()).createPost(any(), any());
    }

    @Test
    void postBodyHasTheAuthorTheFileIdsAndNoFileLinks() {
        UploadFile file = UploadFile.of("IMAGE", IMAGE).withTarget("urn:li:image:1", "https://put/i1", 0);
        LinkedInUploadData row = new LinkedInUploadData(accountId, uploadId, LinkedInStep.POST, List.of(file), null, null);
        Upload upload = upload(PostType.IMAGE, UploadStatus.PUBLISHING,
                "{\"commentary\":\"hi\",\"visibility\":\"PUBLIC\",\"images\":[{\"image_url\":\"" + IMAGE
                        + "\",\"altText\":\"alt\"}]}");

        JsonNode body = LinkedInUploader.body(upload, row, "urn:li:person:me");

        assertThat(body.path("author").asString()).isEqualTo("urn:li:person:me");
        assertThat(body.path("lifecycleState").asString()).isEqualTo("PUBLISHED");
        assertThat(body.path("commentary").asString()).isEqualTo("hi");
        assertThat(body.path("visibility").asString()).isEqualTo("PUBLIC");
        assertThat(body.path("content").path("media").path("id").asString()).isEqualTo("urn:li:image:1");
        assertThat(body.path("content").path("media").path("altText").asString()).isEqualTo("alt");
        assertThat(body.has("images")).isFalse();
        assertThat(body.toString()).doesNotContain("_url").doesNotContain("files.test");
    }

    @Test
    void videoPostFlowMakesEachCallOnceAndPostsOnce() {
        when(files.size(VIDEO)).thenReturn(300_000L);
        when(client.initVideo(any(), anyLong(), anyBoolean(), anyBoolean(), any()))
                .thenReturn(new VideoTarget("urn:li:video:1", "token", parts(), null, null));
        when(client.put(anyString(), any(), anyLong(), eq("PART"), any())).thenReturn("e0", "e1", "e2");
        when(client.videoStatus("urn:li:video:1", tokens)).thenReturn("AVAILABLE");
        when(client.createPost(any(), any())).thenReturn("urn:li:share:7");
        String request = "{\"video_url\":\"" + VIDEO + "\",\"commentary\":\"hi\",\"title\":\"T\"}";

        UploadStatus status = UploadStatus.ACCEPTED;
        for (int i = 0; i < 30 && !status.finished(); i++) {
            status = uploader.step(upload(PostType.VIDEO, status, request), context).status();
        }

        assertThat(status).isEqualTo(UploadStatus.PUBLISHED);
        verify(client, times(1)).initVideo(any(), anyLong(), anyBoolean(), anyBoolean(), any());
        verify(client, times(3)).put(anyString(), any(), anyLong(), eq("PART"), any());
        verify(client, times(1)).finishVideo(eq("urn:li:video:1"), eq("token"), eq(List.of("e0", "e1", "e2")), any());
        ArgumentCaptor<JsonNode> body = ArgumentCaptor.forClass(JsonNode.class);
        verify(client, times(1)).createPost(body.capture(), any());
        assertThat(body.getValue().path("content").path("media").path("id").asString()).isEqualTo("urn:li:video:1");
        assertThat(body.getValue().path("content").path("media").path("title").asString()).isEqualTo("T");
        assertThat(uploader.result(upload(PostType.VIDEO, status, request))).hasValueSatisfying(
                r -> assertThat(r.postId()).isEqualTo("urn:li:share:7"));
    }

    @Test
    void finishedUploadsAreLeftAlone() {
        assertThat(uploader.step(upload(PostType.TEXT, UploadStatus.PUBLISHED, "{}"), context).status())
                .isEqualTo(UploadStatus.PUBLISHED);
    }

    private static boolean anyBoolean() {
        return org.mockito.ArgumentMatchers.anyBoolean();
    }
}
