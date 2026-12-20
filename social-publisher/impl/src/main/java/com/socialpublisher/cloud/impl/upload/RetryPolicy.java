package com.socialpublisher.cloud.impl.upload;

import com.socialpublisher.cloud.impl.config.UploadProperties;
import java.time.Duration;
import java.util.List;
import org.springframework.stereotype.Component;

/** Only a timeout or a 5xx is tried again: 10 s, 30 s, 90 s, 4.5 min, 13.5 min (`app.uploads.retry-delays`). The next failure is final. */
@Component
public class RetryPolicy {
    private final List<Duration> delays;

    public RetryPolicy(UploadProperties properties) {
        this.delays = properties.retryDelays();
    }

    /** The wait before the next try, given how many tries have failed so far; null when there are no more. */
    public Duration delayAfter(int failures) {
        return failures >= 1 && failures <= delays.size() ? delays.get(failures - 1) : null;
    }
}
