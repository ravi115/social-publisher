package com.socialpublisher.cloud.impl.media;

import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class MediaDownloaderTest {
    @Test
    void refusesPlainHttpAndInternalAddresses() {
        for (String url : new String[] {"http://example.com/v.mp4", "https://127.0.0.1/v.mp4", "https://10.0.0.5/v.mp4",
                "https://169.254.169.254/latest", "https://[::1]/v.mp4", "https://[fd00::1]/v.mp4", "file:///etc/passwd"}) {
            assertThrows(IllegalArgumentException.class, () -> MediaDownloader.requirePublicHttps(url), url);
        }
    }
}
