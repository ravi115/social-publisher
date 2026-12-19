package com.socialpublisher.cloud.api.linkedin;

import java.util.List;

/**
 * One file a post needs. kind: IMAGE, DOCUMENT, VIDEO, ARTICLE_IMAGE. url is the caller's link; urn is LinkedIn's
 * ID of the file; the other fields belong to a video (its parts, token, cover and captions).
 */
public record UploadFile(String kind, String url, String urn, String uploadUrl, long size, String uploadToken,
                         List<Part> parts, String thumbnailUrl, String captionsUrl, String thumbnailSource,
                         String captionsSource, boolean thumbnailDone, boolean captionsDone, boolean finished,
                         boolean done) {
    public static UploadFile of(String kind, String url) {
        return new UploadFile(kind, url, null, null, 0, null, List.of(), null, null, null, null, false, false, false,
                false);
    }

    public boolean initialised() {
        return urn != null;
    }

    public UploadFile with(boolean done) {
        return new UploadFile(kind, url, urn, uploadUrl, size, uploadToken, parts, thumbnailUrl, captionsUrl,
                thumbnailSource, captionsSource, thumbnailDone, captionsDone, finished, done);
    }

    public UploadFile withParts(List<Part> parts) {
        return new UploadFile(kind, url, urn, uploadUrl, size, uploadToken, parts, thumbnailUrl, captionsUrl,
                thumbnailSource, captionsSource, thumbnailDone, captionsDone, finished, done);
    }

    public UploadFile withTarget(String urn, String uploadUrl, long size) {
        return new UploadFile(kind, url, urn, uploadUrl, size, uploadToken, parts, thumbnailUrl, captionsUrl,
                thumbnailSource, captionsSource, thumbnailDone, captionsDone, finished, done);
    }

    public UploadFile withVideo(String urn, long size, String token, List<Part> parts, String thumbnailUrl,
                                String captionsUrl) {
        return new UploadFile(kind, url, urn, null, size, token, parts, thumbnailUrl, captionsUrl, thumbnailSource,
                captionsSource, thumbnailDone, captionsDone, finished, done);
    }

    public UploadFile withSources(String thumbnailSource, String captionsSource) {
        return new UploadFile(kind, url, urn, uploadUrl, size, uploadToken, parts, thumbnailUrl, captionsUrl,
                thumbnailSource, captionsSource, thumbnailDone, captionsDone, finished, done);
    }

    public UploadFile withExtras(boolean thumbnailDone, boolean captionsDone, boolean finished) {
        return new UploadFile(kind, url, urn, uploadUrl, size, uploadToken, parts, thumbnailUrl, captionsUrl,
                thumbnailSource, captionsSource, thumbnailDone, captionsDone, finished, done);
    }
}
