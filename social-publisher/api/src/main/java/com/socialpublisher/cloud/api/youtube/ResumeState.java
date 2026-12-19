package com.socialpublisher.cloud.api.youtube;

/** How far a resumable upload is: the next byte YouTube wants, and the video ID once the file is complete. */
public record ResumeState(long nextByte, String videoId) {
    public boolean complete() {
        return videoId != null;
    }
}
