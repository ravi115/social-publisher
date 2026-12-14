package com.socialpublisher.cloud.impl.media;

import org.slf4j.LoggerFactory;
import org.slf4j.Logger;
import com.socialpublisher.cloud.impl.config.AppProperties;
import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;
import java.util.UUID;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

/** Temporary public links through any S3-compatible store (Cloudflare R2, AWS S3). */
@Component
public class MediaStorage {
    private static final Logger log = LoggerFactory.getLogger(MediaStorage.class);
    private final AppProperties.S3 s3;

    public MediaStorage(AppProperties properties) {
        this.s3 = properties.s3();
    }

    public boolean configured() {
        return s3.configured();
    }

    public record Staged(String key, String url) {
    }

    public Staged stage(Path file, String contentType) {
        String key = "staging/" + UUID.randomUUID();
        log.info("Staging media as {}", key);
        try (S3Client client = client(); S3Presigner presigner = presigner()) {
            client.putObject(r -> r.bucket(s3.bucket()).key(key).contentType(contentType), file);
            String url = presigner.presignGetObject(p -> p.signatureDuration(Duration.ofHours(1))
                    .getObjectRequest(g -> g.bucket(s3.bucket()).key(key))).url().toString();
            return new Staged(key, url);
        }
    }

    public void delete(String key) {
        try (S3Client client = client()) {
            client.deleteObject(r -> r.bucket(s3.bucket()).key(key));
        }
    }

    private S3Client client() {
        var builder = S3Client.builder().region(Region.of(s3.region())).credentialsProvider(credentials())
                .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build());
        if (!s3.endpoint().isBlank()) builder.endpointOverride(URI.create(s3.endpoint()));
        return builder.build();
    }

    private S3Presigner presigner() {
        var builder = S3Presigner.builder().region(Region.of(s3.region())).credentialsProvider(credentials())
                .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build());
        if (!s3.endpoint().isBlank()) builder.endpointOverride(URI.create(s3.endpoint()));
        return builder.build();
    }

    private StaticCredentialsProvider credentials() {
        return StaticCredentialsProvider.create(AwsBasicCredentials.create(s3.accessKey(), s3.secretKey()));
    }
}
