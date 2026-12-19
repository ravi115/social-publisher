package com.socialpublisher.cloud.impl.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** app.uploads.*: how the workers run. */
@ConfigurationProperties("app.uploads")
public record UploadProperties(Integer pollSeconds, Integer checkSeconds, Integer maxConcurrent,
                               Integer leaseSeconds, Integer chunkMb, Integer transferTimeoutSeconds,
                               Boolean requireHttps) {
    public UploadProperties {
        pollSeconds = pollSeconds == null ? 5 : pollSeconds;
        checkSeconds = checkSeconds == null ? 10 : checkSeconds;
        maxConcurrent = maxConcurrent == null ? 50 : maxConcurrent;
        leaseSeconds = leaseSeconds == null ? 120 : leaseSeconds;
        chunkMb = chunkMb == null ? 32 : chunkMb;
        transferTimeoutSeconds = transferTimeoutSeconds == null ? 1200 : transferTimeoutSeconds;
        requireHttps = requireHttps == null || requireHttps;
    }

    /** A multiple of 256 KB, as YouTube requires for every piece but the last. */
    public long chunkBytes() {
        long bytes = chunkMb * 1024L * 1024L;
        return Math.max(262144L, bytes / 262144L * 262144L);
    }
}
