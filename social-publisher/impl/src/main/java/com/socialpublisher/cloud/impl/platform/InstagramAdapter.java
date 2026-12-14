package com.socialpublisher.cloud.impl.platform;

import org.slf4j.LoggerFactory;
import org.slf4j.Logger;
import com.socialpublisher.cloud.api.Platform;
import com.socialpublisher.cloud.api.PlatformAdapter;
import com.socialpublisher.cloud.api.Profile;
import com.socialpublisher.cloud.api.PublishCommand;
import com.socialpublisher.cloud.api.TokenSet;
import com.socialpublisher.cloud.impl.config.AppProperties;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;

/** Instagram API with Instagram Login. Instagram downloads the media from a public URL. */
@Component
public class InstagramAdapter implements PlatformAdapter {
    private static final Logger log = LoggerFactory.getLogger(InstagramAdapter.class);
    private static final String GRAPH = "https://graph.instagram.com";
    private final RestClient http;
    private final AppProperties.Client client;

    public InstagramAdapter(RestClient http, AppProperties properties) {
        this.http = http;
        this.client = properties.instagram();
    }

    public Platform platform() {
        return Platform.INSTAGRAM;
    }

    public boolean configured() {
        return client.configured();
    }

    public String authorizationUrl(String state, String redirectUri) {
        return UriComponentsBuilder.fromUriString("https://www.instagram.com/oauth/authorize")
                .queryParam("client_id", client.clientId())
                .queryParam("redirect_uri", redirectUri)
                .queryParam("response_type", "code")
                .queryParam("scope", "instagram_business_basic,instagram_business_content_publish")
                .queryParam("state", state)
                .encode().toUriString();
    }

    public TokenSet exchangeCode(String code, String redirectUri) {
        Map<?, ?> shortLived = http.post().uri("https://api.instagram.com/oauth/access_token")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(Http.form("client_id", client.clientId(), "client_secret", client.clientSecret(),
                        "grant_type", "authorization_code", "redirect_uri", redirectUri, "code", code))
                .retrieve().body(Map.class);
        return Http.tokens(get(GRAPH + "/access_token", Http.form("grant_type", "ig_exchange_token",
                "client_secret", client.clientSecret(), "access_token", Http.string(shortLived, "access_token"))), null);
    }

    public TokenSet refresh(TokenSet current) {
        return Http.tokens(get(GRAPH + "/refresh_access_token",
                Http.form("grant_type", "ig_refresh_token", "access_token", current.accessToken())), null);
    }

    /**
     * A pasted token may be short or long lived. Try to exchange it, then to refresh it. A long lived token
     * younger than 24 hours allows neither, so it is taken to have its full 60 days left.
     */
    @Override
    public TokenSet adopt(String accessToken) {
        try {
            return Http.tokens(get(GRAPH + "/access_token", Http.form("grant_type", "ig_exchange_token",
                    "client_secret", client.clientSecret(), "access_token", accessToken)), null);
        } catch (RestClientResponseException notShortLived) {
            log.info("Token could not be exchanged, trying a refresh", notShortLived);
            try {
                return refresh(new TokenSet(accessToken, null, null));
            } catch (RestClientResponseException tooNewToRefresh) {
                log.warn("Token could not be refreshed, assuming 60 days remain", tooNewToRefresh);
                return new TokenSet(accessToken, null, Instant.now().plus(Duration.ofDays(60)));
            }
        }
    }

    public Profile profile(TokenSet tokens) {
        Map<?, ?> me = get(GRAPH + "/me", Http.form("fields", "user_id,username", "access_token", tokens.accessToken()));
        return new Profile(Http.string(me, "user_id"), Http.string(me, "username"));
    }

    public void validate(PublishCommand command) {
        if (command.mediaUrl() == null) {
            throw new IllegalArgumentException("Instagram needs mediaUrl, or a file with S3/R2 storage configured");
        }
        if (!command.isVideo() && !command.isImage()) throw new IllegalArgumentException("Instagram needs an image or video");
        if (command.caption() != null && command.caption().length() > 2200) {
            throw new IllegalArgumentException("Caption is over 2200 characters");
        }
    }

    public String publish(TokenSet tokens, Profile account, PublishCommand command) {
        String base = GRAPH + "/" + client.apiVersion() + "/";
        var container = Http.form("caption", command.caption() == null ? "" : command.caption(),
                "access_token", tokens.accessToken());
        if (command.isVideo()) {
            container.add("media_type", "REELS");
            container.add("video_url", command.mediaUrl());
        } else {
            container.add("image_url", command.mediaUrl());
        }
        log.info("Creating Instagram {} container", command.isVideo() ? "reel" : "image");
        String creationId = Http.string(post(base + account.externalId() + "/media", container), "id");
        log.info("Waiting for Instagram to process container {}", creationId);
        Http.await("Instagram media processing", () -> {
            Object status = get(base + creationId, Http.form("fields", "status_code", "access_token", tokens.accessToken()))
                    .get("status_code");
            if ("ERROR".equals(status) || "EXPIRED".equals(status)) {
                throw new IllegalStateException("Instagram could not process the media: " + status);
            }
            return "FINISHED".equals(status);
        });
        return Http.string(post(base + account.externalId() + "/media_publish",
                Http.form("creation_id", creationId, "access_token", tokens.accessToken())), "id");
    }

    private Map<?, ?> get(String url, MultiValueMap<String, String> query) {
        var builder = UriComponentsBuilder.fromUriString(url);
        query.keySet().forEach(key -> builder.queryParam(key, "{" + key + "}"));
        URI uri = builder.encode().build(query.toSingleValueMap());
        return http.get().uri(uri).retrieve().body(Map.class);
    }

    private Map<?, ?> post(String url, MultiValueMap<String, String> form) {
        return http.post().uri(url).contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form)
                .retrieve().body(Map.class);
    }
}
