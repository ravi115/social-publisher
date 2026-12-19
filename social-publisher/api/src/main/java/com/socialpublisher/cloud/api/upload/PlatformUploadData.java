package com.socialpublisher.cloud.api.upload;

import java.util.UUID;

/** One row of a platform's own upload table. */
public interface PlatformUploadData {
    UUID accountId();

    UUID uploadId();

    /** The platform's ID of the post (media ID, video ID, post URN); null until known. */
    String postId();

    String permalink();
}
