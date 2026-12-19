package com.socialpublisher.cloud.impl.upload;

import com.socialpublisher.cloud.api.InvalidRequestException;
import com.socialpublisher.cloud.api.NotFoundException;
import com.socialpublisher.cloud.api.PlatformCallException;
import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.upload.PlatformUploader;
import com.socialpublisher.cloud.api.upload.StepResult;
import com.socialpublisher.cloud.api.upload.Upload;
import com.socialpublisher.cloud.api.upload.UploadContext;
import com.socialpublisher.cloud.api.upload.UploadError;
import com.socialpublisher.cloud.api.upload.UploadStatus;
import com.socialpublisher.cloud.impl.config.UploadProperties;
import jakarta.annotation.PreDestroy;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Runs the steps. Every replica runs one: a replica claims a due row with one conditional update, so only one
 * runs a given step. It knows nothing about any platform.
 */
@Component
public class UploadWorker {
    private static final Logger LOG = LoggerFactory.getLogger(UploadWorker.class);

    private final UploadRepository uploads;
    private final UploadContexts contexts;
    private final RetryPolicy retry;
    private final UploadProperties properties;
    private final Map<PlatformType, PlatformUploader> uploaders = new EnumMap<>(PlatformType.class);
    private final ExecutorService steps = Executors.newVirtualThreadPerTaskExecutor();
    private final ScheduledExecutorService heartbeat = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "upload-heartbeat");
        t.setDaemon(true);
        return t;
    });
    private final Semaphore slots;

    public UploadWorker(UploadRepository uploads, UploadContexts contexts, RetryPolicy retry,
                        UploadProperties properties, List<PlatformUploader> platformUploaders) {
        this.uploads = uploads;
        this.contexts = contexts;
        this.retry = retry;
        this.properties = properties;
        platformUploaders.forEach(u -> uploaders.put(u.platform(), u));
        this.slots = new Semaphore(properties.maxConcurrent());
    }

    @Scheduled(fixedDelayString = "${app.uploads.poll-seconds:5}", timeUnit = TimeUnit.SECONDS)
    public void sweep() {
        int free = slots.availablePermits();
        if (free <= 0) {
            return;
        }
        Duration lease = Duration.ofSeconds(properties.leaseSeconds());
        for (Upload upload : uploads.claimDue(free, Instant.now(), lease)) {
            if (!slots.tryAcquire()) {
                // Hand the hold back at once so another replica, or the next sweep, can take it.
                uploads.update(new UploadKey(upload.accountId(), upload.id()),
                        new UploadChange(upload.status(), upload.attempts(), Instant.now(), upload.error()));
                continue;
            }
            steps.execute(() -> {
                try {
                    run(upload);
                } finally {
                    slots.release();
                }
            });
        }
    }

    void run(Upload upload) {
        UploadKey key = new UploadKey(upload.accountId(), upload.id());
        Duration lease = Duration.ofSeconds(properties.leaseSeconds());
        long every = Math.max(1, properties.leaseSeconds() / 4);
        ScheduledFuture<?> beat = heartbeat.scheduleWithFixedDelay(() -> {
            try {
                uploads.extend(key, Instant.now(), lease);
            } catch (RuntimeException e) {
                LOG.warn("Could not extend the hold on upload {}", upload.id());
            }
        }, every, every, TimeUnit.SECONDS);
        UploadChange change;
        try {
            change = stepChange(upload);
        } finally {
            beat.cancel(false);
        }
        try {
            uploads.update(key, change);
        } catch (RuntimeException e) {
            // The hold lapses by itself and the step is read again from the platform's own row.
            LOG.error("Could not save the result of a step of upload {}", upload.id(), e);
        }
    }

    private UploadChange stepChange(Upload upload) {
        try {
            PlatformUploader uploader = uploaders.get(upload.platform());
            if (uploader == null) {
                return failed(upload, UploadError.service("This platform cannot be uploaded to"));
            }
            UploadContext context = contexts.load(upload.accountId());
            long started = System.nanoTime();
            StepResult result = uploader.step(upload, context);
            UploadStatus status = result.status();
            LOG.info("Upload {} {} {} -> {} in {} ms", upload.id(), upload.platform(), upload.status(), status,
                    (System.nanoTime() - started) / 1_000_000);
            // Progress resets the count of failures in a row.
            return new UploadChange(status, 0, Instant.now().plus(result.nextIn()), null);
        } catch (PlatformCallException e) {
            int failures = upload.attempts() + 1;
            Duration wait = e.retryable() ? retry.delayAfter(failures) : null;
            if (wait != null) {
                LOG.warn("Upload {} step failed ({}), try {} in {}", upload.id(), e.getMessage(), failures, wait);
                return new UploadChange(upload.status(), failures, Instant.now().plus(wait), UploadError.of(e));
            }
            return failed(upload, UploadError.of(e));
        } catch (InvalidRequestException | NotFoundException e) {
            // Something the caller can act on (a dead file link, an expired sign-in): say it plainly.
            return failed(upload, UploadError.service(e.getMessage()));
        } catch (RuntimeException | LinkageError e) {
            // An Error must not end the step silently: the upload would sit held until the lease runs out.
            LOG.error("Upload {} failed", upload.id(), e);
            return failed(upload, UploadError.service("The upload failed inside the service. See the service log."));
        }
    }

    private static UploadChange failed(Upload upload, UploadError error) {
        LOG.warn("Upload {} {} failed: {} {} {}", upload.id(), upload.platform(), error.source(), error.status(),
                error.detail());
        return new UploadChange(UploadStatus.FAILED, upload.attempts(), Instant.now(), error);
    }

    @PreDestroy
    void stop() {
        heartbeat.shutdownNow();
        steps.shutdown();
    }
}
