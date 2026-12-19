package com.socialpublisher.cloud.impl.upload;

import com.socialpublisher.cloud.api.upload.PlatformUploadData;
import java.util.Optional;
import java.util.UUID;

/** One platform's own upload table. A platform repository never reads another platform's table. */
public interface PlatformUploadRepository<T extends PlatformUploadData> {
    Optional<T> find(UUID accountId, UUID uploadId);

    T save(T data);
}
