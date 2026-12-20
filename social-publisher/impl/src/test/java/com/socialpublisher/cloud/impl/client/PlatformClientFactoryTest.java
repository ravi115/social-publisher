package com.socialpublisher.cloud.impl.client;

import static org.assertj.core.api.Assertions.assertThat;

import com.socialpublisher.cloud.api.PlatformRegistration;
import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.PlatformUrls;
import com.socialpublisher.cloud.impl.config.AppProperties;
import com.socialpublisher.cloud.impl.config.HttpProperties;
import com.socialpublisher.cloud.impl.config.UploadProperties;
import java.io.IOException;
import java.net.URI;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class PlatformClientFactoryTest {
    private final CloseableHttpClient pool = HttpClients.createMinimal();
    private final PlatformUrls urls = new PlatformUrls(URI.create("https://auth.test"),
            URI.create("https://token.test"), URI.create("https://api.test"));
    private final AppProperties properties = new AppProperties("key", "enc", "https://me.test/social-publisher", null,
            Map.of(PlatformType.YOUTUBE, urls, PlatformType.LINKEDIN, urls, PlatformType.INSTAGRAM, urls));
    private final PlatformClientFactory factory = new PlatformClientFactory(properties, pool,
            new HttpProperties(null, null, null, null, null, null, null),
            new UploadProperties(null, null, null, null, null, null, null, null));

    @AfterEach
    void closePool() throws IOException {
        pool.close();
    }

    private PlatformRegistration registration(UUID id, PlatformType platform, Instant updatedAt) {
        return new PlatformRegistration(id, platform, Map.of("client_id", "id", "client_secret", "s", "scope", "x",
                "config_id", "1", "api_version", "v1"), true, null, "https://me.test/callback", Instant.EPOCH,
                updatedAt);
    }

    @Test
    void clientIsKeptWhileTheRegistrationIsUnchanged() {
        UUID id = UUID.randomUUID();
        Instant updated = Instant.parse("2026-01-01T00:00:00Z");
        var first = factory.clientFor(registration(id, PlatformType.YOUTUBE, updated));
        var second = factory.clientFor(registration(id, PlatformType.YOUTUBE, updated));
        assertThat(second).isSameAs(first);
    }

    @Test
    void clientIsRebuiltAfterUpdatedAtChanges() {
        UUID id = UUID.randomUUID();
        var first = factory.clientFor(registration(id, PlatformType.YOUTUBE, Instant.parse("2026-01-01T00:00:00Z")));
        var rebuilt = factory.clientFor(registration(id, PlatformType.YOUTUBE, Instant.parse("2026-01-02T00:00:00Z")));
        assertThat(rebuilt).isNotSameAs(first);
        var kept = factory.clientFor(registration(id, PlatformType.YOUTUBE, Instant.parse("2026-01-02T00:00:00Z")));
        assertThat(kept).isSameAs(rebuilt);
    }

    @Test
    void eachRegistrationGetsItsOwnClientOfTheRightKind() {
        Instant updated = Instant.now();
        assertThat(factory.clientFor(registration(UUID.randomUUID(), PlatformType.YOUTUBE, updated)))
                .isInstanceOf(YouTubeClient.class);
        assertThat(factory.clientFor(registration(UUID.randomUUID(), PlatformType.LINKEDIN, updated)))
                .isInstanceOf(LinkedInClient.class);
        assertThat(factory.clientFor(registration(UUID.randomUUID(), PlatformType.INSTAGRAM, updated)))
                .isInstanceOf(InstagramClient.class);
    }

    @Test
    void typedAccessorsReturnTheSameKeptClient() {
        UUID id = UUID.randomUUID();
        PlatformRegistration r = registration(id, PlatformType.YOUTUBE, Instant.now());
        assertThat(factory.youtube(r)).isSameAs(factory.clientFor(r));
    }
}
