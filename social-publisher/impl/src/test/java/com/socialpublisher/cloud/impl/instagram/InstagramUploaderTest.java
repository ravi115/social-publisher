package com.socialpublisher.cloud.impl.instagram;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.socialpublisher.cloud.api.Account;
import com.socialpublisher.cloud.api.PlatformCallException;
import com.socialpublisher.cloud.api.PlatformRegistration;
import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.PostType;
import com.socialpublisher.cloud.api.TokenSet;
import com.socialpublisher.cloud.api.instagram.ContainerStatus;
import com.socialpublisher.cloud.api.instagram.InstagramUploadData;
import com.socialpublisher.cloud.api.upload.StepResult;
import com.socialpublisher.cloud.api.upload.Upload;
import com.socialpublisher.cloud.api.upload.UploadContext;
import com.socialpublisher.cloud.api.upload.UploadStatus;
import com.socialpublisher.cloud.impl.client.InstagramClient;
import com.socialpublisher.cloud.impl.client.PlatformClientFactory;
import com.socialpublisher.cloud.impl.config.UploadProperties;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

class InstagramUploaderTest {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private final InstagramUploadRepository data = mock(InstagramUploadRepository.class);
    private final PlatformClientFactory clients = mock(PlatformClientFactory.class);
    private final InstagramClient client = mock(InstagramClient.class);
    private final PlatformRegistration registration = new PlatformRegistration(UUID.randomUUID(),
            PlatformType.INSTAGRAM, Map.of(), true, null, "https://x/cb", Instant.now(), Instant.now());
    private final UUID accountId = UUID.randomUUID();
    private final UUID uploadId = UUID.randomUUID();
    private final Account account = new Account(accountId, PlatformType.INSTAGRAM, "ig-user", "u", "U", null,
            List.of(), Instant.now(), null, true, Instant.now(), Instant.now());
    private final TokenSet tokens = new TokenSet("tok", null, Instant.now(), null, List.of());
    private final UploadContext context = new UploadContext(account, registration, tokens);
    private final InstagramUploader uploader = new InstagramUploader(data, clients, new UploadProperties(null, 10,
            null, null, null, null, null, null));

    InstagramUploaderTest() {
        when(clients.instagram(registration)).thenReturn(client);
        when(data.save(any())).thenAnswer(call -> call.getArgument(0));
    }

    private Upload upload(PostType type, UploadStatus status, String requestJson) {
        return new Upload(accountId, uploadId, PlatformType.INSTAGRAM, type, JSON.readTree(requestJson), status, null,
                0, Instant.now(), null, Instant.now(), Instant.now());
    }

    private void row(String container, List<String> items, String media, String permalink) {
        when(data.find(accountId, uploadId)).thenReturn(Optional.of(
                new InstagramUploadData(accountId, uploadId, container, items, media, permalink)));
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> sentFields() {
        ArgumentCaptor<Map<String, Object>> fields = ArgumentCaptor.forClass(Map.class);
        verify(client).createContainer(eq("ig-user"), fields.capture(), eq(tokens));
        return fields.getValue();
    }

    @Test
    void imageContainerIsCreatedWithTheCallersFieldsUnchangedAndSaved() {
        when(data.find(accountId, uploadId)).thenReturn(Optional.empty());
        when(client.createContainer(eq("ig-user"), anyMap(), eq(tokens))).thenReturn("c1");
        Upload upload = upload(PostType.IMAGE, UploadStatus.ACCEPTED,
                "{\"image_url\":\"https://h/a.jpg\",\"caption\":\"hi\",\"alt_text\":\"alt\"}");

        StepResult result = uploader.step(upload, context);

        assertThat(sentFields()).containsOnly(Map.entry("image_url", "https://h/a.jpg"), Map.entry("caption", "hi"),
                Map.entry("alt_text", "alt"));
        assertThat(result.status()).isEqualTo(UploadStatus.PROCESSING);
        assertThat(result.nextIn()).isEqualTo(Duration.ofSeconds(10));
        ArgumentCaptor<InstagramUploadData> saved = ArgumentCaptor.forClass(InstagramUploadData.class);
        verify(data).save(saved.capture());
        assertThat(saved.getValue().containerId()).isEqualTo("c1");
    }

    @Test
    void reelAndStoryOnlyAddTheirMediaType() {
        when(data.find(accountId, uploadId)).thenReturn(Optional.empty());
        when(client.createContainer(any(), anyMap(), any())).thenReturn("c1");

        uploader.step(upload(PostType.REEL, UploadStatus.ACCEPTED, "{\"video_url\":\"https://h/v.mp4\"}"), context);

        assertThat(sentFields()).containsOnly(Map.entry("video_url", "https://h/v.mp4"),
                Map.entry("media_type", "REELS"));
    }

    @Test
    void acceptedRowThatAlreadyHasAContainerMovesOnWithoutCreatingAnother() {
        row("c1", List.of(), null, null);

        StepResult result = uploader.step(upload(PostType.IMAGE, UploadStatus.ACCEPTED, "{}"), context);

        assertThat(result.status()).isEqualTo(UploadStatus.PROCESSING);
        verify(client, never()).createContainer(any(), anyMap(), any());
    }

    @Test
    void carouselCreatesOneItemContainerPerStepAndKeepsTheOnesAlreadyMade() {
        row(null, List.of("i1"), null, null);
        when(client.createContainer(eq("ig-user"), anyMap(), eq(tokens))).thenReturn("i2");
        Upload upload = upload(PostType.CAROUSEL, UploadStatus.ACCEPTED,
                "{\"items\":[{\"image_url\":\"https://h/1.jpg\"},{\"video_url\":\"https://h/2.mp4\"}],\"caption\":\"c\"}");

        StepResult result = uploader.step(upload, context);

        assertThat(sentFields()).containsOnly(Map.entry("video_url", "https://h/2.mp4"),
                Map.entry("is_carousel_item", true), Map.entry("media_type", "VIDEO"));
        ArgumentCaptor<InstagramUploadData> saved = ArgumentCaptor.forClass(InstagramUploadData.class);
        verify(data).save(saved.capture());
        assertThat(saved.getValue().itemContainerIds()).containsExactly("i1", "i2");
        assertThat(result.status()).isEqualTo(UploadStatus.PROCESSING);
    }

    @Test
    void carouselMakesTheNextItemRightAwayWhileItemsAreMissing() {
        when(data.find(accountId, uploadId)).thenReturn(Optional.empty());
        when(client.createContainer(any(), anyMap(), any())).thenReturn("i1");
        Upload upload = upload(PostType.CAROUSEL, UploadStatus.ACCEPTED,
                "{\"items\":[{\"image_url\":\"https://h/1.jpg\"},{\"image_url\":\"https://h/2.jpg\"}]}");

        StepResult result = uploader.step(upload, context);

        assertThat(result.status()).isEqualTo(UploadStatus.ACCEPTED);
        assertThat(result.nextIn()).isZero();
    }

    @Test
    void carouselParentIsCreatedOnlyWhenEveryItemIsFinished() {
        row(null, List.of("i1", "i2"), null, null);
        when(client.containerStatus("i1", tokens)).thenReturn(new ContainerStatus("FINISHED", null));
        when(client.containerStatus("i2", tokens)).thenReturn(new ContainerStatus("IN_PROGRESS", null));
        Upload upload = upload(PostType.CAROUSEL, UploadStatus.PROCESSING, "{\"caption\":\"c\"}");

        StepResult waiting = uploader.step(upload, context);

        assertThat(waiting.status()).isEqualTo(UploadStatus.PROCESSING);
        verify(client, never()).createContainer(any(), anyMap(), any());

        when(client.containerStatus("i2", tokens)).thenReturn(new ContainerStatus("FINISHED", null));
        when(client.createContainer(eq("ig-user"), anyMap(), eq(tokens))).thenReturn("parent");
        uploader.step(upload, context);

        assertThat(sentFields()).containsOnly(Map.entry("caption", "c"), Map.entry("media_type", "CAROUSEL"),
                Map.entry("children", List.of("i1", "i2")));
    }

    @Test
    void finishedContainerMovesToPublishing() {
        row("c1", List.of(), null, null);
        when(client.containerStatus("c1", tokens)).thenReturn(new ContainerStatus("FINISHED", null));

        assertThat(uploader.step(upload(PostType.IMAGE, UploadStatus.PROCESSING, "{}"), context).status())
                .isEqualTo(UploadStatus.PUBLISHING);
    }

    @Test
    void containerInProgressIsCheckedAgainLater() {
        row("c1", List.of(), null, null);
        when(client.containerStatus("c1", tokens)).thenReturn(new ContainerStatus("IN_PROGRESS", null));

        StepResult result = uploader.step(upload(PostType.IMAGE, UploadStatus.PROCESSING, "{}"), context);

        assertThat(result.status()).isEqualTo(UploadStatus.PROCESSING);
        assertThat(result.nextIn()).isEqualTo(Duration.ofSeconds(10));
    }

    @Test
    void containerInErrorFailsAtOnceWithInstagramsReasonAndIsNotRetryable() {
        row("c1", List.of(), null, null);
        when(client.containerStatus("c1", tokens)).thenReturn(new ContainerStatus("ERROR", "Bad aspect ratio"));

        assertThatThrownBy(() -> uploader.step(upload(PostType.IMAGE, UploadStatus.PROCESSING, "{}"), context))
                .isInstanceOfSatisfying(PlatformCallException.class, e -> {
                    assertThat(e.platformStatus()).isEqualTo(400);
                    assertThat(e.retryable()).isFalse();
                    assertThat(e.userMessage()).contains("Bad aspect ratio", "ERROR");
                });
    }

    @Test
    void publishingPublishesAFinishedContainerOnceAndSavesTheMediaIdBeforeReadingThePermalink() {
        row("c1", List.of(), null, null);
        when(client.containerStatus("c1", tokens)).thenReturn(new ContainerStatus("FINISHED", null));
        when(client.publish("ig-user", "c1", tokens)).thenReturn("m1");
        when(client.media("m1", tokens)).thenReturn(JSON.readTree("{\"id\":\"m1\",\"permalink\":\"https://ig/p/m1\"}"));

        StepResult result = uploader.step(upload(PostType.IMAGE, UploadStatus.PUBLISHING, "{}"), context);

        assertThat(result.status()).isEqualTo(UploadStatus.PUBLISHED);
        ArgumentCaptor<InstagramUploadData> saved = ArgumentCaptor.forClass(InstagramUploadData.class);
        verify(data, org.mockito.Mockito.times(2)).save(saved.capture());
        assertThat(saved.getAllValues().get(0).mediaId()).isEqualTo("m1");
        assertThat(saved.getAllValues().get(0).permalink()).isNull();
        assertThat(saved.getAllValues().get(1).permalink()).isEqualTo("https://ig/p/m1");
    }

    @Test
    void containerAlreadyPublishedAfterACrashEndsPublishedWithNoPostIdAndIsNotPublishedAgain() {
        InstagramUploadData stored = new InstagramUploadData(accountId, uploadId, "c1", List.of(), null, null);
        when(data.find(accountId, uploadId)).thenReturn(Optional.of(stored));
        when(client.containerStatus("c1", tokens)).thenReturn(new ContainerStatus("PUBLISHED", null));

        StepResult result = uploader.step(upload(PostType.IMAGE, UploadStatus.PUBLISHING, "{}"), context);

        assertThat(result.status()).isEqualTo(UploadStatus.PUBLISHED);
        verify(client, never()).publish(any(), any(), any());
        assertThat(uploader.result(upload(PostType.IMAGE, UploadStatus.PUBLISHED, "{}")))
                .hasValueSatisfying(r -> {
                    assertThat(r.postId()).isNull();
                    assertThat(r.permalink()).isNull();
                });
    }

    @Test
    void publishingAfterACrashWithTheMediaIdSavedOnlyReadsThePermalink() {
        row("c1", List.of(), "m1", null);
        when(client.media("m1", tokens)).thenReturn(JSON.readTree("{\"permalink\":\"https://ig/p/m1\"}"));

        StepResult result = uploader.step(upload(PostType.IMAGE, UploadStatus.PUBLISHING, "{}"), context);

        assertThat(result.status()).isEqualTo(UploadStatus.PUBLISHED);
        verify(client, never()).publish(any(), any(), any());
        verify(client, never()).containerStatus(any(), any());
    }

    @Test
    void containerThatIsNotReadyAtPublishingFailsInsteadOfPublishing() {
        row("c1", List.of(), null, null);
        when(client.containerStatus("c1", tokens)).thenReturn(new ContainerStatus("EXPIRED", null));

        assertThatThrownBy(() -> uploader.step(upload(PostType.IMAGE, UploadStatus.PUBLISHING, "{}"), context))
                .isInstanceOf(PlatformCallException.class);
        verify(client, never()).publish(any(), any(), any());
    }

    @Test
    void permalinkIsOptionalWhenInstagramDoesNotReturnOne() {
        row("c1", List.of(), "m1", null);
        when(client.media("m1", tokens)).thenReturn(JSON.readTree("{\"id\":\"m1\"}"));

        assertThat(uploader.step(upload(PostType.IMAGE, UploadStatus.PUBLISHING, "{}"), context).status())
                .isEqualTo(UploadStatus.PUBLISHED);
    }

    @Test
    void clientErrorFromInstagramPropagatesAsNotRetryable() {
        when(data.find(accountId, uploadId)).thenReturn(Optional.empty());
        when(client.createContainer(any(), anyMap(), any())).thenThrow(
                new PlatformCallException("bad", null, 400, null, "Invalid image", false));

        assertThatThrownBy(() -> uploader.step(upload(PostType.IMAGE, UploadStatus.ACCEPTED, "{}"), context))
                .isInstanceOfSatisfying(PlatformCallException.class, e -> assertThat(e.retryable()).isFalse());
        verify(data, never()).save(any());
    }

    @Test
    void serverErrorFromInstagramPropagatesAsRetryableAndSavesNothing() {
        when(data.find(accountId, uploadId)).thenReturn(Optional.empty());
        when(client.createContainer(any(), anyMap(), any())).thenThrow(
                new PlatformCallException("down", null, 503, null, "Unavailable", false));

        assertThatThrownBy(() -> uploader.step(upload(PostType.IMAGE, UploadStatus.ACCEPTED, "{}"), context))
                .isInstanceOfSatisfying(PlatformCallException.class, e -> assertThat(e.retryable()).isTrue());
        verify(data, never()).save(any());
    }

    @Test
    void finishedUploadsAreLeftAlone() {
        row("c1", List.of(), "m1", null);

        StepResult result = uploader.step(upload(PostType.IMAGE, UploadStatus.PUBLISHED, "{}"), context);

        assertThat(result.status()).isEqualTo(UploadStatus.PUBLISHED);
    }

    @Test
    void resultGivesTheMediaIdAndPermalinkFromTheRow() {
        row("c1", List.of(), "m1", "https://ig/p/m1");

        assertThat(uploader.result(upload(PostType.IMAGE, UploadStatus.PUBLISHED, "{}")))
                .hasValueSatisfying(r -> {
                    assertThat(r.postId()).isEqualTo("m1");
                    assertThat(r.permalink()).isEqualTo("https://ig/p/m1");
                });
    }
}
