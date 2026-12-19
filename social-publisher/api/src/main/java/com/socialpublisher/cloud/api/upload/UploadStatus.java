package com.socialpublisher.cloud.api.upload;

/** Where an upload is. The same five for every platform; a platform may skip one. */
public enum UploadStatus {
    ACCEPTED, PROCESSING, PUBLISHING, PUBLISHED, FAILED;

    public boolean finished() {
        return this == PUBLISHED || this == FAILED;
    }
}
