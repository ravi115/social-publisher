package com.socialpublisher.cloud.api.linkedin;

/** One part of a video: bytes firstByte..lastByte go to url; etag is kept once LinkedIn has it. */
public record Part(long firstByte, long lastByte, String url, String etag) {
    public Part withEtag(String etag) {
        return new Part(firstByte, lastByte, url, etag);
    }

    public boolean done() {
        return etag != null;
    }
}
