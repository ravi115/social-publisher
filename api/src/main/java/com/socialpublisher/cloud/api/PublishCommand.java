package com.socialpublisher.cloud.api;

import java.nio.file.Path;

/** One thing to publish. Exactly the fields that are set decide the post type. */
public record PublishCommand(String title, String caption, String privacy, boolean madeForKids,
                             Path file, String contentType, String mediaUrl) {

    public boolean isVideo() {
        return contentType != null && contentType.startsWith("video/");
    }

    public boolean isImage() {
        return contentType != null && contentType.startsWith("image/");
    }
}
