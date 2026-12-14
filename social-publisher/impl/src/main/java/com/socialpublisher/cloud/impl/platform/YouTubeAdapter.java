package com.socialpublisher.cloud.impl.platform;

import org.slf4j.LoggerFactory;
import org.slf4j.Logger;
import com.socialpublisher.cloud.api.Platform;
import com.socialpublisher.cloud.api.PlatformAdapter;
import com.socialpublisher.cloud.api.Profile;
import com.socialpublisher.cloud.api.PublishCommand;
import com.socialpublisher.cloud.api.TokenSet;
import com.socialpublisher.cloud.impl.config.AppProperties;
import java.time.Duration;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

@Component
public class YouTubeAdapter implements PlatformAdapter {
    private static final Logger log = LoggerFactory.getLogger(YouTubeAdapter.class);
    private static final String TOKEN_URL = "https://oauth2.googleapis.com/token";
    private final RestClient http;
    private final AppProperties.Client client;

    public YouTubeAdapter(RestClient http, AppProperties properties) {
        this.http = http;
        this.client = properties.youtube();
    }

    public Platform platform() {
        return Platform.YOUTUBE;
    }

    public boolean configured() {
        return client.configured();
    }

    public String authorizationUrl(String state, String redirectUri) {
        return UriComponentsBuilder.fromUriString("https://accounts.google.com/o/oauth2/v2/auth")
                .queryParam("client_id", client.clientId())
                .queryParam("redirect_uri", redirectUri)
                .queryParam("response_type", "code")
                .queryParam("scope", "https://www.googleapis.com/auth/youtube.upload https://www.googleapis.com/auth/youtube.readonly")
                .queryParam("access_type", "offline")
                .queryParam("prompt", "consent")
                .queryParam("state", state)
                .encode().toUriString();
    }

    public TokenSet exchangeCode(String code, String redirectUri) {
        return Http.tokens(http.post().uri(TOKEN_URL).contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(Http.form("client_id", client.clientId(), "client_secret", client.clientSecret(),
                        "code", code, "grant_type", "authorization_code", "redirect_uri", redirectUri))
                .retrieve().body(Map.class), null);
    }

    public TokenSet refresh(TokenSet current) {
        if (current.refreshToken() == null) throw new IllegalStateException("Reconnect the YouTube account");
        return Http.tokens(http.post().uri(TOKEN_URL).contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(Http.form("client_id", client.clientId(), "client_secret", client.clientSecret(),
                        "refresh_token", current.refreshToken(), "grant_type", "refresh_token"))
                .retrieve().body(Map.class), current.refreshToken());
    }

    public Duration refreshWindow() {
        return Duration.ofMinutes(5);
    }

    public Profile profile(TokenSet tokens) {
        Map<?, ?> body = http.get().uri("https://www.googleapis.com/youtube/v3/channels?part=snippet&mine=true")
                .headers(h -> h.setBearerAuth(tokens.accessToken())).retrieve().body(Map.class);
        if (!(body.get("items") instanceof List<?> items) || items.isEmpty()) {
            throw new IllegalStateException("This Google account has no YouTube channel");
        }
        Map<?, ?> channel = (Map<?, ?>) items.getFirst();
        return new Profile(Http.string(channel, "id"), Http.string((Map<?, ?>) channel.get("snippet"), "title"));
    }

    public void validate(PublishCommand command) {
        if (command.file() == null || !command.isVideo()) throw new IllegalArgumentException("YouTube needs a video file");
        if (command.title() == null || command.title().isBlank() || command.title().length() > 100) {
            throw new IllegalArgumentException("YouTube needs a title of 1 to 100 characters");
        }
        if (command.privacy() != null && !Set.of("private", "unlisted", "public").contains(command.privacy())) {
            throw new IllegalArgumentException("privacy must be private, unlisted or public");
        }
    }

    public String publish(TokenSet tokens, Profile account, PublishCommand command) {
        long size;
        try {
            size = Files.size(command.file());
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read upload", e);
        }
        // privacyStatus is always sent: YouTube treats a missing value as public.
        var metadata = Map.of(
                "snippet", Map.of("title", command.title(), "description", command.caption() == null ? "" : command.caption()),
                "status", Map.of("privacyStatus", command.privacy() == null ? "private" : command.privacy(),
                        "selfDeclaredMadeForKids", command.madeForKids()));
        log.info("Starting YouTube upload of {} bytes", size);
        URI session = http.post()
                .uri("https://www.googleapis.com/upload/youtube/v3/videos?uploadType=resumable&part=snippet,status")
                .headers(h -> {
                    h.setBearerAuth(tokens.accessToken());
                    h.set("X-Upload-Content-Type", command.contentType());
                    h.set("X-Upload-Content-Length", Long.toString(size));
                })
                .contentType(MediaType.APPLICATION_JSON).body(metadata)
                .retrieve().toBodilessEntity().getHeaders().getLocation();
        if (session == null) throw new IllegalStateException("YouTube did not return an upload address");
        log.info("Sending video to YouTube");
        Map<?, ?> video = http.put().uri(session)
                .headers(h -> h.setBearerAuth(tokens.accessToken()))
                .contentType(MediaType.parseMediaType(command.contentType()))
                .body(new FileSystemResource(command.file()))
                .retrieve().body(Map.class);
        return Http.string(video, "id");
    }
}
