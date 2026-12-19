package com.socialpublisher.cloud.api.upload;

/** What a platform handed back: its ID of the post and the public link. Either may be empty. */
public record UploadResult(String postId, String permalink) {
}
