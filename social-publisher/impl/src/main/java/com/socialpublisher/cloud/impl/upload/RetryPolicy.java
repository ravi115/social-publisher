package com.socialpublisher.cloud.impl.upload;

import java.time.Duration;
import org.springframework.stereotype.Component;

/** Only a timeout or a 5xx is tried again: 10 s, 30 s, 90 s, 4.5 min, 13.5 min. The sixth failure is final. */
@Component
public class RetryPolicy {
    private static final Duration[] DELAYS = {Duration.ofSeconds(10), Duration.ofSeconds(30), Duration.ofSeconds(90),
            Duration.ofSeconds(270), Duration.ofSeconds(810)};

    /** The wait before the next try, given how many tries have failed so far; null when there are no more. */
    public Duration delayAfter(int failures) {
        return failures >= 1 && failures <= DELAYS.length ? DELAYS[failures - 1] : null;
    }
}
