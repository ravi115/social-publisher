package com.socialpublisher.cloud.api.upload;

/** An upload with its result, for the status and list calls. */
public record UploadView(Upload upload, UploadResult result) {
}
