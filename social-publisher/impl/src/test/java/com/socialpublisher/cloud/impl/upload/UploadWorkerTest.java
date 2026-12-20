package com.socialpublisher.cloud.impl.upload;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.socialpublisher.cloud.api.InvalidRequestException;
import com.socialpublisher.cloud.api.NotFoundException;
import com.socialpublisher.cloud.api.PlatformCallException;
import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.PostType;
import com.socialpublisher.cloud.api.upload.ErrorSource;
import com.socialpublisher.cloud.api.upload.PlatformUploader;
import com.socialpublisher.cloud.api.upload.StepResult;
import com.socialpublisher.cloud.api.upload.Upload;
import com.socialpublisher.cloud.api.upload.UploadContext;
import com.socialpublisher.cloud.api.upload.UploadStatus;
import com.socialpublisher.cloud.impl.config.UploadProperties;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

class UploadWorkerTest {
    private final UploadRepository uploads = mock(UploadRepository.class);
    private final UploadContexts contexts = mock(UploadContexts.class);
    private final PlatformUploader youtube = mock(PlatformUploader.class);
    private final UploadContext context = new UploadContext(null, null, null);
    private final UUID accountId = UUID.randomUUID();
    private UploadWorker worker;

    private UploadWorker worker(int maxConcurrent, PlatformUploader... uploaders) {
        UploadProperties properties = new UploadProperties(null, null, maxConcurrent, null, null, null, null, null);
        worker = new UploadWorker(uploads, contexts, new RetryPolicy(new UploadProperties(null, null, null, null, null, null, null, null)), properties, List.of(uploaders));
        return worker;
    }

    private void youtubeUploader() {
        when(youtube.platform()).thenReturn(PlatformType.YOUTUBE);
        when(contexts.load(accountId)).thenReturn(context);
    }

    private Upload upload(PlatformType platform, UploadStatus status, int attempts) {
        return new Upload(accountId, UUID.randomUUID(), platform, PostType.VIDEO,
                JsonMapper.builder().build().createObjectNode(), status, null, attempts, Instant.now(), null,
                Instant.now(), Instant.now());
    }

    private UploadChange saved() {
        ArgumentCaptor<UploadChange> change = ArgumentCaptor.forClass(UploadChange.class);
        verify(uploads, timeout(5000)).update(any(UploadKey.class), change.capture());
        return change.getValue();
    }

    @AfterEach
    void stop() {
        if (worker != null) {
            worker.stop();
        }
    }

    @Test
    void eachStatusRunsTheStepOfItsPlatformAndSavesTheNewStatus() {
        youtubeUploader();
        Upload upload = upload(PlatformType.YOUTUBE, UploadStatus.PROCESSING, 0);
        when(youtube.step(upload, context)).thenReturn(StepResult.later(UploadStatus.PUBLISHING, Duration.ofSeconds(10)));
        worker(5, youtube).run(upload);

        UploadChange change = saved();
        assertThat(change.status()).isEqualTo(UploadStatus.PUBLISHING);
        assertThat(change.error()).isNull();
        assertThat(change.nextRunAt()).isAfter(Instant.now().plusSeconds(5));
    }

    @Test
    void progressResetsTheCountOfFailuresInARow() {
        youtubeUploader();
        Upload upload = upload(PlatformType.YOUTUBE, UploadStatus.PROCESSING, 3);
        when(youtube.step(upload, context)).thenReturn(StepResult.now(UploadStatus.PROCESSING));
        worker(5, youtube).run(upload);

        assertThat(saved().attempts()).isZero();
    }

    @Test
    void stepIsGivenTheContextOfTheUploadsAccount() {
        youtubeUploader();
        Upload upload = upload(PlatformType.YOUTUBE, UploadStatus.ACCEPTED, 0);
        when(youtube.step(upload, context)).thenReturn(StepResult.published());
        worker(5, youtube).run(upload);

        assertThat(saved().status()).isEqualTo(UploadStatus.PUBLISHED);
        verify(contexts).load(accountId);
    }

    @Test
    void timeoutLeavesTheRowRetryableWithTheFirstDelay() {
        youtubeUploader();
        Upload upload = upload(PlatformType.YOUTUBE, UploadStatus.PROCESSING, 0);
        when(youtube.step(upload, context)).thenThrow(PlatformCallException.network("timed out", null));
        worker(5, youtube).run(upload);

        UploadChange change = saved();
        assertThat(change.status()).isEqualTo(UploadStatus.PROCESSING);
        assertThat(change.attempts()).isEqualTo(1);
        assertThat(change.error().source()).isEqualTo(ErrorSource.NETWORK);
        assertThat(Duration.between(Instant.now(), change.nextRunAt())).isBetween(Duration.ofSeconds(8),
                Duration.ofSeconds(11));
    }

    @Test
    void platform5xxIsRetriedWithTheDelayOfItsAttemptNumber() {
        youtubeUploader();
        Upload upload = upload(PlatformType.YOUTUBE, UploadStatus.PROCESSING, 2);
        when(youtube.step(upload, context)).thenThrow(
                new PlatformCallException("down", null, 503, null, "Service unavailable", false));
        worker(5, youtube).run(upload);

        UploadChange change = saved();
        assertThat(change.status()).isEqualTo(UploadStatus.PROCESSING);
        assertThat(change.attempts()).isEqualTo(3);
        assertThat(Duration.between(Instant.now(), change.nextRunAt())).isBetween(Duration.ofSeconds(85),
                Duration.ofSeconds(91));
    }

    @Test
    void sixthFailureInARowEndsFailed() {
        youtubeUploader();
        Upload upload = upload(PlatformType.YOUTUBE, UploadStatus.PROCESSING, 5);
        when(youtube.step(upload, context)).thenThrow(
                new PlatformCallException("down", null, 500, null, "Server error", false));
        worker(5, youtube).run(upload);

        UploadChange change = saved();
        assertThat(change.status()).isEqualTo(UploadStatus.FAILED);
        assertThat(change.error().source()).isEqualTo(ErrorSource.PLATFORM);
        assertThat(change.error().status()).isEqualTo(500);
    }

    @Test
    void platform4xxFailsAtOnceWithoutRetry() {
        youtubeUploader();
        Upload upload = upload(PlatformType.YOUTUBE, UploadStatus.PROCESSING, 0);
        when(youtube.step(upload, context)).thenThrow(
                new PlatformCallException("bad", null, 400, null, "Bad request", false));
        worker(5, youtube).run(upload);

        UploadChange change = saved();
        assertThat(change.status()).isEqualTo(UploadStatus.FAILED);
        assertThat(change.error().status()).isEqualTo(400);
    }

    @Test
    void invalidRequestFromAStepFailsWithItsMessage() {
        youtubeUploader();
        Upload upload = upload(PlatformType.YOUTUBE, UploadStatus.ACCEPTED, 0);
        when(youtube.step(upload, context)).thenThrow(new InvalidRequestException("The file link answered 404"));
        worker(5, youtube).run(upload);

        UploadChange change = saved();
        assertThat(change.status()).isEqualTo(UploadStatus.FAILED);
        assertThat(change.error().source()).isEqualTo(ErrorSource.SERVICE);
        assertThat(change.error().detail()).isEqualTo("The file link answered 404");
    }

    @Test
    void missingAccountFailsTheUploadWithoutCallingThePlatform() {
        when(youtube.platform()).thenReturn(PlatformType.YOUTUBE);
        when(contexts.load(accountId)).thenThrow(new NotFoundException("Account not found"));
        Upload upload = upload(PlatformType.YOUTUBE, UploadStatus.ACCEPTED, 0);
        worker(5, youtube).run(upload);

        assertThat(saved().status()).isEqualTo(UploadStatus.FAILED);
        verify(youtube, never()).step(any(), any());
    }

    @Test
    void unexpectedExceptionFailsWithAFixedMessageAndNoInternalDetail() {
        youtubeUploader();
        Upload upload = upload(PlatformType.YOUTUBE, UploadStatus.PROCESSING, 0);
        when(youtube.step(upload, context)).thenThrow(new IllegalStateException("secret internal detail"));
        worker(5, youtube).run(upload);

        UploadChange change = saved();
        assertThat(change.status()).isEqualTo(UploadStatus.FAILED);
        assertThat(change.error().detail()).doesNotContain("secret internal detail");
    }

    @Test
    void platformWithoutAnUploaderFailsTheUpload() {
        Upload upload = upload(PlatformType.LINKEDIN, UploadStatus.ACCEPTED, 0);
        when(youtube.platform()).thenReturn(PlatformType.YOUTUBE);
        worker(5, youtube).run(upload);

        assertThat(saved().status()).isEqualTo(UploadStatus.FAILED);
        verify(youtube, never()).step(any(), any());
    }

    @Test
    void failureToSaveTheResultDoesNotEscapeTheWorker() {
        youtubeUploader();
        Upload upload = upload(PlatformType.YOUTUBE, UploadStatus.PROCESSING, 0);
        when(youtube.step(upload, context)).thenReturn(StepResult.published());
        org.mockito.Mockito.doThrow(new IllegalStateException("db down")).when(uploads)
                .update(any(UploadKey.class), any(UploadChange.class));

        worker(5, youtube).run(upload);

        verify(uploads).update(any(UploadKey.class), any(UploadChange.class));
    }

    @Test
    void sweepAsksForAsManyUploadsAsThereAreFreeSlots() {
        youtubeUploader();
        when(uploads.claimDue(anyInt(), any(), any())).thenReturn(List.of());
        worker(7, youtube).sweep();

        verify(uploads).claimDue(org.mockito.ArgumentMatchers.eq(7), any(Instant.class), any(Duration.class));
    }

    @Test
    void sweepClaimsNothingWhileEverySlotIsBusy() throws Exception {
        youtubeUploader();
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        Upload upload = upload(PlatformType.YOUTUBE, UploadStatus.PROCESSING, 0);
        when(youtube.step(any(), any())).thenAnswer(call -> {
            started.countDown();
            release.await();
            return StepResult.published();
        });
        when(uploads.claimDue(anyInt(), any(), any())).thenReturn(List.of(upload));
        worker(1, youtube).sweep();
        started.await();

        worker.sweep();

        verify(uploads, org.mockito.Mockito.times(1)).claimDue(anyInt(), any(), any());
        release.countDown();
        saved();
    }

    @Test
    void uploadClaimedBeyondTheSlotLimitIsHandedBackUnrunAndUnchanged() throws Exception {
        youtubeUploader();
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        Upload first = upload(PlatformType.YOUTUBE, UploadStatus.PROCESSING, 2);
        Upload second = upload(PlatformType.YOUTUBE, UploadStatus.PUBLISHING, 1);
        when(youtube.step(first, context)).thenAnswer(call -> {
            started.countDown();
            release.await();
            return StepResult.published();
        });
        // The repository hands back two although only one slot is free.
        when(uploads.claimDue(anyInt(), any(), any())).thenReturn(List.of(first, second));
        worker(1, youtube).sweep();
        started.await();

        ArgumentCaptor<UploadKey> key = ArgumentCaptor.forClass(UploadKey.class);
        ArgumentCaptor<UploadChange> change = ArgumentCaptor.forClass(UploadChange.class);
        verify(uploads, timeout(5000)).update(key.capture(), change.capture());
        assertThat(key.getValue().id()).isEqualTo(second.id());
        assertThat(change.getValue().status()).isEqualTo(UploadStatus.PUBLISHING);
        assertThat(change.getValue().attempts()).isEqualTo(1);
        verify(youtube, never()).step(second, context);
        release.countDown();
    }

    @Test
    void slotIsFreedWhenTheStepEnds() throws Exception {
        youtubeUploader();
        Upload upload = upload(PlatformType.YOUTUBE, UploadStatus.PROCESSING, 0);
        when(youtube.step(any(), any())).thenReturn(StepResult.published());
        when(uploads.claimDue(anyInt(), any(), any())).thenReturn(List.of(upload)).thenReturn(List.of());
        worker(1, youtube).sweep();
        saved();

        // The permit is released in a finally after update(); wait for it.
        long end = System.currentTimeMillis() + 5000;
        while (System.currentTimeMillis() < end) {
            worker.sweep();
            try {
                verify(uploads, org.mockito.Mockito.atLeast(2)).claimDue(anyInt(), any(), any());
                return;
            } catch (AssertionError retry) {
                Thread.sleep(20);
            }
        }
        verify(uploads, org.mockito.Mockito.atLeast(2)).claimDue(anyInt(), any(), any());
    }
}
