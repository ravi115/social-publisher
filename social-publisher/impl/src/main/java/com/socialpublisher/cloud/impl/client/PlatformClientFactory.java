package com.socialpublisher.cloud.impl.client;

import com.socialpublisher.cloud.api.PlatformClient;
import com.socialpublisher.cloud.api.PlatformRegistration;
import com.socialpublisher.cloud.api.PlatformUrls;
import com.socialpublisher.cloud.impl.config.AppProperties;
import com.socialpublisher.cloud.impl.config.HttpProperties;
import com.socialpublisher.cloud.impl.config.UploadProperties;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Creates a client on first use, keeps it, and rebuilds it when the registration changes. Every client shares one
 * connection pool; two RestClients sit on it, one for API calls and one for file bytes (a longer timeout).
 */
@Component
public class PlatformClientFactory {
    private record Cached(Instant updatedAt, PlatformClient client) {
    }

    private final Map<UUID, Cached> cache = new ConcurrentHashMap<>();
    private final AppProperties properties;
    private final RestClient http;
    private final RestClient transfer;

    public PlatformClientFactory(AppProperties properties, CloseableHttpClient pool, HttpProperties httpProperties,
                                 UploadProperties uploads) {
        this.properties = properties;
        this.http = restClient(pool, Duration.ofSeconds(httpProperties.apiTimeoutSeconds()));
        this.transfer = restClient(pool, Duration.ofSeconds(uploads.transferTimeoutSeconds()));
    }

    private static RestClient restClient(CloseableHttpClient pool, Duration readTimeout) {
        var factory = new HttpComponentsClientHttpRequestFactory(pool);
        factory.setReadTimeout(readTimeout);
        return RestClient.builder().requestFactory(factory).build();
    }

    /** For reading the caller's file links, on the pool and with the file timeout. */
    public RestClient transferClient() {
        return transfer;
    }

    public PlatformClient clientFor(PlatformRegistration registration) {
        return cache.compute(registration.id(), (id, cached) ->
                cached != null && cached.updatedAt().equals(registration.updatedAt())
                        ? cached : new Cached(registration.updatedAt(), create(registration))).client();
    }

    public InstagramClient instagram(PlatformRegistration registration) {
        return (InstagramClient) clientFor(registration);
    }

    public YouTubeClient youtube(PlatformRegistration registration) {
        return (YouTubeClient) clientFor(registration);
    }

    public LinkedInClient linkedin(PlatformRegistration registration) {
        return (LinkedInClient) clientFor(registration);
    }

    private PlatformClient create(PlatformRegistration r) {
        PlatformUrls urls = properties.platforms().get(r.platform());
        return switch (r.platform()) {
            case YOUTUBE -> new YouTubeClient(r.appConfig(), urls, http, transfer);
            case LINKEDIN -> new LinkedInClient(r.appConfig(), urls, http, transfer);
            case INSTAGRAM -> new InstagramClient(r.appConfig(), urls, http, transfer);
        };
    }
}
