package com.socialpublisher.cloud.impl.upload;

import com.socialpublisher.cloud.api.upload.Upload;
import com.socialpublisher.cloud.api.upload.UploadFilter;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** The database operations on the upload table. Every method takes the account. */
public interface UploadRepository {
    Upload save(Upload upload);

    Optional<Upload> find(UUID accountId, UUID uploadId);

    /** Claims up to {@code limit} due uploads, at most one per account, and returns the ones this replica won. */
    List<Upload> claimDue(int limit, Instant now, Duration lease);

    /** Extends the hold of an upload this replica is running. */
    boolean extend(UploadKey key, Instant now, Duration lease);

    void update(UploadKey key, UploadChange change);

    /** True while the account has an upload that is not PUBLISHED or FAILED. */
    boolean hasActive(UUID accountId);

    void deleteByAccount(UUID accountId);

    Page list(UUID accountId, UploadFilter filter, int page, int size);

    record Page(List<Upload> items, long total) {
    }
}
