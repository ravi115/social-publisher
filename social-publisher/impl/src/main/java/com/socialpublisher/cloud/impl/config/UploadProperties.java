package com.socialpublisher.cloud.impl.config;

import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** app.uploads.*: how the workers run. */
@ConfigurationProperties("app.uploads")
public record UploadProperties(Integer pollSeconds, Integer checkSeconds, Integer maxConcurrent,
                               Integer leaseSeconds, Integer chunkMb, Integer transferTimeoutSeconds,
                               Boolean requireHttps, List<Duration> retryDelays) {
    public UploadProperties {
        pollSeconds = pollSeconds == null ? 5 : pollSeconds;
        checkSeconds = checkSeconds == null ? 10 : checkSeconds;
        maxConcurrent = maxConcurrent == null ? 50 : maxConcurrent;
        leaseSeconds = leaseSeconds == null ? 120 : leaseSeconds;
        chunkMb = chunkMb == null ? 32 : chunkMb;
        transferTimeoutSeconds = transferTimeoutSeconds == null ? 1200 : transferTimeoutSeconds;
        requireHttps = requireHttps == null || requireHttps;
        retryDelays = retryDelays == null || retryDelays.isEmpty()
                ? List.of(Duration.ofSeconds(10), Duration.ofSeconds(30), Duration.ofSeconds(90), Duration.ofSeconds(270),
                        Duration.ofSeconds(810))
                : List.copyOf(retryDelays);
    }

    /** A multiple of 256 KB, as YouTube requires for every piece but the last. */
    public long chunkBytes() {
        long bytes = chunkMb * 1024L * 1024L;
        return Math.max(262144L, bytes / 262144L * 262144L);
    }
}
