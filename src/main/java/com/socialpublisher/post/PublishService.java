package com.socialpublisher.post;

import com.socialpublisher.account.Account;
import com.socialpublisher.account.AccountRepository;
import com.socialpublisher.account.AccountService;
import com.socialpublisher.config.AppProperties;
import com.socialpublisher.media.MediaStorage;
import com.socialpublisher.platform.PlatformAdapter;
import com.socialpublisher.platform.Profile;
import com.socialpublisher.platform.PublishCommand;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.multipart.MultipartFile;

@Service
public class PublishService {
    private static final Logger log = LoggerFactory.getLogger(PublishService.class);
    private final AccountRepository accounts;
    private final AccountService accountService;
    private final PostRepository posts;
    private final MediaStorage storage;
    private final Path workDir;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    public PublishService(AccountRepository accounts, AccountService accountService, PostRepository posts,
                          MediaStorage storage, AppProperties properties) {
        this.accounts = accounts;
        this.accountService = accountService;
        this.posts = posts;
        this.storage = storage;
        this.workDir = Path.of(properties.workDir());
    }

    @EventListener(ApplicationReadyEvent.class)
    void recover() {
        int count = posts.markInterrupted();
        if (count > 0) log.warn("{} post(s) were interrupted and are now UNKNOWN", count);
    }

    public record Request(UUID accountId, String title, String caption, String privacy, boolean madeForKids,
                          String mediaUrl, String mediaType) {
    }

    /** Validates, records the post and publishes in the background. Never retries, to avoid double posts. */
    public Post submit(Request request, MultipartFile upload, String idempotencyKey) {
        if (idempotencyKey != null) {
            var existing = posts.findByKey(idempotencyKey);
            if (existing.isPresent()) return existing.get();
        }
        Account account = accounts.get(request.accountId());
        PlatformAdapter adapter = accountService.adapter(account.platform());
        Path file = null;
        boolean handedOff = false;
        try {
            String type = request.mediaType();
            if (upload != null && !upload.isEmpty()) {
                Files.createDirectories(workDir);
                file = Files.createTempFile(workDir, "upload-", ".bin");
                upload.transferTo(file);
                type = upload.getContentType();
            }
            boolean needsUrl = file != null && account.platform() == com.socialpublisher.platform.Platform.INSTAGRAM;
            if (needsUrl && !storage.configured()) {
                throw new IllegalArgumentException("Set the S3/R2 variables to upload files to Instagram, or pass mediaUrl");
            }
            var command = new PublishCommand(request.title(), request.caption(), request.privacy(), request.madeForKids(),
                    file, type, needsUrl ? "pending" : request.mediaUrl());
            adapter.validate(command);
            UUID id = UUID.randomUUID();
            if (!posts.insert(id, account.id(), idempotencyKey, request.title(), request.caption())) {
                return posts.findByKey(idempotencyKey).orElseThrow();
            }
            Path owned = file;
            executor.submit(() -> run(id, account, adapter, command, needsUrl, owned));
            handedOff = true;
            return posts.get(id);
        } catch (IOException e) {
            throw new IllegalStateException("Could not store the upload", e);
        } finally {
            if (!handedOff) delete(file);
        }
    }

    private void run(UUID id, Account account, PlatformAdapter adapter, PublishCommand command, boolean needsUrl, Path file) {
        String stagedKey = null;
        try {
            if (needsUrl) {
                var staged = storage.stage(file, command.contentType());
                stagedKey = staged.key();
                command = new PublishCommand(command.title(), command.caption(), command.privacy(), command.madeForKids(),
                        file, command.contentType(), staged.url());
            }
            String externalId = adapter.publish(accountService.freshTokens(account.id()),
                    new Profile(account.externalId(), account.displayName()), command);
            posts.published(id, externalId);
        } catch (RestClientResponseException e) {
            // Status and body only: request URLs can carry tokens.
            fail(id, "HTTP " + e.getStatusCode().value() + ": " + e.getResponseBodyAsString());
        } catch (Exception e) {
            fail(id, e instanceof IllegalStateException ? e.getMessage() : e.getClass().getSimpleName());
        } finally {
            if (stagedKey != null) storage.delete(stagedKey);
            delete(file);
        }
    }

    private void fail(UUID id, String error) {
        log.warn("Post {} failed: {}", id, error);
        posts.failed(id, error);
    }

    private void delete(Path file) {
        if (file == null) return;
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            log.warn("Could not delete temporary file {}", file);
        }
    }
}
