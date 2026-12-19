package com.socialpublisher.cloud.api.instagram;

import com.socialpublisher.cloud.api.upload.PlatformUploadData;
import java.util.List;
import java.util.UUID;

public record InstagramUploadData(UUID accountId, UUID uploadId, String containerId, List<String> itemContainerIds,
                                  String mediaId, String permalink) implements PlatformUploadData {
    public static InstagramUploadData empty(UUID accountId, UUID uploadId) {
        return new InstagramUploadData(accountId, uploadId, null, List.of(), null, null);
    }

    @Override
    public String postId() {
        return mediaId;
    }
}
