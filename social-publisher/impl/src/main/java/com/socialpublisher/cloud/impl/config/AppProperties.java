package com.socialpublisher.cloud.impl.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app")
public record AppProperties(String apiKey, String encryptionKey, String redirectBase, String workDir,
                            Client youtube, Client linkedin, Client instagram, S3 s3) {

    public record Client(String clientId, String clientSecret, String apiVersion) {
        public boolean configured() {
            return clientId != null && !clientId.isBlank() && clientSecret != null && !clientSecret.isBlank();
        }
    }

    public record S3(String endpoint, String bucket, String accessKey, String secretKey, String region) {
        public boolean configured() {
            return bucket != null && !bucket.isBlank() && accessKey != null && !accessKey.isBlank();
        }
    }
}
