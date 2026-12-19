package com.socialpublisher.cloud.api.youtube;

import com.socialpublisher.cloud.api.upload.PlatformUploadData;
import java.util.UUID;

public record YouTubeUploadData(UUID accountId, UUID uploadId, YouTubeStep step, String uploadUri, Long fileSize,
                                String videoId, String permalink) implements PlatformUploadData {
    public static YouTubeUploadData empty(UUID accountId, UUID uploadId) {
        return new YouTubeUploadData(accountId, uploadId, YouTubeStep.SEND, null, null, null, null);
    }

    public YouTubeUploadData with(YouTubeStep step) {
        return new YouTubeUploadData(accountId, uploadId, step, uploadUri, fileSize, videoId, permalink);
    }

    public YouTubeUploadData started(String uploadUri, long fileSize) {
        return new YouTubeUploadData(accountId, uploadId, YouTubeStep.SEND, uploadUri, fileSize, videoId, permalink);
    }

    public YouTubeUploadData uploaded(String videoId, String permalink, YouTubeStep next) {
        return new YouTubeUploadData(accountId, uploadId, next, uploadUri, fileSize, videoId, permalink);
    }

    @Override
    public String postId() {
        return videoId;
    }
}
