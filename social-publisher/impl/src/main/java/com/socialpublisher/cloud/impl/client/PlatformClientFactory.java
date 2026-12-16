package com.socialpublisher.cloud.impl.client;

import com.socialpublisher.cloud.api.PlatformClient;
import com.socialpublisher.cloud.api.PlatformRegistration;
import com.socialpublisher.cloud.api.PlatformUrls;
import com.socialpublisher.cloud.impl.config.AppProperties;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** Creates a client on first use, keeps it, and rebuilds it when the registration changes. */
@Component
public class PlatformClientFactory {
    private record Cached(Instant updatedAt, PlatformClient client) {
    }

    private final Map<UUID, Cached> cache = new ConcurrentHashMap<>();
    private final AppProperties properties;
    private final RestClient http;

    public PlatformClientFactory(AppProperties properties) {
        this.properties = properties;
        var factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build());
        factory.setReadTimeout(Duration.ofSeconds(30));
        this.http = RestClient.builder().requestFactory(factory).build();
    }

    public PlatformClient clientFor(PlatformRegistration registration) {
        return cache.compute(registration.id(), (id, cached) ->
                cached != null && cached.updatedAt().equals(registration.updatedAt())
                        ? cached : new Cached(registration.updatedAt(), create(registration))).client();
    }

    private PlatformClient create(PlatformRegistration r) {
        PlatformUrls urls = properties.platforms().get(r.platform());
        return switch (r.platform()) {
            case YOUTUBE -> new YouTubeClient(r.appConfig(), urls, http);
            case LINKEDIN -> new LinkedInClient(r.appConfig(), urls, http);
            case INSTAGRAM -> new InstagramClient(r.appConfig(), urls, http);
        };
    }
}
