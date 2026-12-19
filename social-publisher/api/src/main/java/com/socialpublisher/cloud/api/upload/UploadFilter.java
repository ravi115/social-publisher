package com.socialpublisher.cloud.api.upload;

import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.PostType;

/** Every field is optional; null means any. */
public record UploadFilter(UploadStatus status, PlatformType platform, PostType postType) {
}
