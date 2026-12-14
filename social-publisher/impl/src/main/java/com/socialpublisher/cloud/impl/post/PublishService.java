package com.socialpublisher.cloud.impl.post;

import com.socialpublisher.cloud.api.Account;
import com.socialpublisher.cloud.api.Platform;
import com.socialpublisher.cloud.api.PlatformAdapter;
import com.socialpublisher.cloud.api.Post;
import com.socialpublisher.cloud.api.Profile;
import com.socialpublisher.cloud.api.PublishCommand;
import com.socialpublisher.cloud.api.PublishOperations;
import com.socialpublisher.cloud.impl.config.AppProperties;
import com.socialpublisher.cloud.impl.media.MediaDownloader;
import com.socialpublisher.cloud.impl.account.AccountRepository;
import com.socialpublisher.cloud.impl.media.MediaStorage;
import com.socialpublisher.cloud.impl.account.AccountService;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientResponseException;

@Service
public class PublishService implements PublishOperations {
    private static final Logger log = LoggerFactory.getLogger(PublishService.class);
    private final AccountRepository accounts;
    private final AccountService accountService;
    private final PostRepository posts;
    private final MediaStorage storage;
    private final MediaDownloader downloader;
    private final Path workDir;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    public PublishService(AccountRepository accounts, AccountService accountService, PostRepository posts,
                          MediaStorage storage, MediaDownloader downloader, AppProperties properties) {
        this.accounts = accounts;
        this.accountService = accountService;
        this.posts = posts;
        this.storage = storage;
        this.downloader = downloader;
        this.workDir = Path.of(properties.workDir());
    }

    @EventListener(ApplicationReadyEvent.class)
    void recover() {
        int count = posts.markInterrupted();
        if (count > 0) log.warn("{} post(s) were interrupted and are now UNKNOWN", count);
    }

    @Override
    public Post get(UUID id) {
        return posts.get(id);
    }

    @Override
    public List<Post> recent() {
        return posts.recent();
    }

    /** Validates, records the post and publishes in the background. Never retries, to avoid double posts. */
    public Post submit(Request request, Upload upload, String idempotencyKey) {
        if (idempotencyKey != null) {
            if (idempotencyKey.length() > 255) throw new IllegalArgumentException("Idempotency-Key is over 255 characters");
            var existing = posts.findByKey(idempotencyKey);
            if (existing.isPresent()) {
                log.info("Idempotency key already used by post {}", existing.get().id());
                return existing.get();
            }
        }
        Account account = accounts.get(request.accountId());
        PlatformAdapter adapter = accountService.adapter(account.platform());
        Path file = null;
        boolean handedOff = false;
        try {
            String type = null;
            boolean hasUpload = upload != null;
            boolean hasUrl = request.mediaUrl() != null && !request.mediaUrl().isBlank();
            if (hasUpload && hasUrl) throw new IllegalArgumentException("Send a file or a mediaUrl, not both");
            if (hasUpload || hasUrl) {
                Files.createDirectories(workDir);
                file = Files.createTempFile(workDir, "upload-", ".bin");
                if (hasUpload) {
                    try (var in = upload.content().getInputStream()) {
                        Files.copy(in, file, StandardCopyOption.REPLACE_EXISTING);
                    }
                    type = upload.contentType();
                } else {
                    type = downloader.download(request.mediaUrl(), file);
                }
            }
            // A platform that pulls media from a URL uses the caller's URL, or a staged copy of the upload.
            boolean needsStaging = hasUpload && adapter.requiresMediaUrl();
            if (needsStaging && !storage.configured()) {
                throw new IllegalArgumentException("Set the S3/R2 variables, or send mediaUrl instead of a file");
            }
            var command = new PublishCommand(request.title(), request.caption(), request.privacy(), request.madeForKids(),
                    file, type, needsStaging ? "pending" : request.mediaUrl());
            adapter.validate(command);
            UUID id = UUID.randomUUID();
            if (!posts.insert(id, account.id(), idempotencyKey, request.title(), request.caption())) {
                return posts.findByKey(idempotencyKey).orElseThrow();
            }
            log.info("Accepted post {} for {} account {} (type {})", id, account.platform(), account.id(), type);
            Path owned = file;
            executor.submit(() -> run(id, account, adapter, command, needsStaging, owned));
            handedOff = true;
            return posts.get(id);
        } catch (IOException e) {
            throw new IllegalStateException("Could not store the upload", e);
        } finally {
            if (!handedOff) delete(file);
        }
    }

    private void run(UUID id, Account account, PlatformAdapter adapter, PublishCommand command, boolean needsStaging, Path file) {
        String stagedKey = null;
        MDC.put("postId", id.toString());
        try {
            log.info("Publishing to {}", account.platform());
            if (needsStaging) {
                var staged = storage.stage(file, command.contentType());
                stagedKey = staged.key();
                command = new PublishCommand(command.title(), command.caption(), command.privacy(), command.madeForKids(),
                        file, command.contentType(), staged.url());
            }
            String externalId = adapter.publish(accountService.freshTokens(account.id()),
                    new Profile(account.externalId(), account.displayName()), command);
            posts.published(id, externalId);
            log.info("Published to {} as {}", account.platform(), externalId);
        } catch (RestClientResponseException e) {
            // Status and body only: request URLs can carry tokens.
            fail(id, "HTTP " + e.getStatusCode().value() + ": " + e.getResponseBodyAsString(), e);
        } catch (Exception e) {
            fail(id, e instanceof IllegalStateException ? e.getMessage() : e.getClass().getSimpleName(), e);
        } finally {
            if (stagedKey != null) {
                try {
                    storage.delete(stagedKey);
                } catch (RuntimeException e) {
                    log.warn("Could not delete staged media {}", stagedKey, e);
                }
            }
            delete(file);
            MDC.remove("postId");
        }
    }

    private void fail(UUID id, String error, Exception cause) {
        log.error("Post {} failed: {}", id, error, cause);
        posts.failed(id, error);
    }

    private void delete(Path file) {
        if (file == null) return;
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            log.warn("Could not delete temporary file {}", file, e);
        }
    }
}
