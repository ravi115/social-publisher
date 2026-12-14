package com.socialpublisher.cloud.api;

import java.util.List;
import java.util.UUID;
import org.springframework.core.io.InputStreamSource;

public interface PublishOperations {

    record Request(UUID accountId, String title, String caption, String privacy, boolean madeForKids,
                   String mediaUrl, String mediaType) {
    }

    record Upload(String contentType, InputStreamSource content) {
    }

    /** upload may be null. */
    Post submit(Request request, Upload upload, String idempotencyKey);

    Post get(UUID id);

    List<Post> recent();
}
