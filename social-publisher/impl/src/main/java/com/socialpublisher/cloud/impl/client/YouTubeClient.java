package com.socialpublisher.cloud.impl.client;

import com.socialpublisher.cloud.api.PlatformAccount;
import com.socialpublisher.cloud.api.PlatformCallException;
import com.socialpublisher.cloud.api.youtube.ResumeState;
import com.socialpublisher.cloud.api.youtube.YouTubePublisher;
import java.io.InputStream;
import java.net.URI;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.node.ObjectNode;
import com.socialpublisher.cloud.api.PlatformUrls;
import com.socialpublisher.cloud.api.TokenSet;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

public class YouTubeClient extends AbstractPlatformClient implements YouTubePublisher {
    public YouTubeClient(Map<String, String> appConfig, PlatformUrls urls, RestClient http) {
        this(appConfig, urls, http, http);
    }

    public YouTubeClient(Map<String, String> appConfig, PlatformUrls urls, RestClient http, RestClient transfer) {
        super(appConfig, urls, http, transfer);
    }

    @Override
    public List<String> requiredPermissions() {
        return List.of("https://www.googleapis.com/auth/youtube.force-ssl");
    }

    @Override
    public String authorizationUrl(String state, String redirectUri) {
        Map<String, String> query = new LinkedHashMap<>();
        query.put("client_id", appConfig.get("client_id"));
        query.put("redirect_uri", redirectUri);
        query.put("response_type", "code");
        query.put("access_type", "offline");
        query.put("prompt", "consent");
        query.put("scope", appConfig.get("scope"));
        query.put("state", state);
        return url(urls.authorizeUrl(), "/o/oauth2/v2/auth", query).toString();
    }

    @Override
    public TokenSet exchangeCode(String code, String redirectUri) {
        Instant now = Instant.now();
        JsonNode token = postForm(url(urls.tokenUrl(), "/token", Map.of()), Map.of(
                "grant_type", "authorization_code", "code", code, "redirect_uri", redirectUri,
                "client_id", appConfig.get("client_id"), "client_secret", appConfig.get("client_secret")));
        return new TokenSet(required(token, "access_token"), text(token, "refresh_token"), now,
                expiry(now, token), scopes(text(token, "scope")));
    }

    @Override
    public List<PlatformAccount> accounts(TokenSet tokens) {
        JsonNode channels = get(url(urls.apiUrl(), "/youtube/v3/channels", Map.of("part", "snippet", "mine", "true")),
                tokens.accessToken());
        List<PlatformAccount> accounts = new ArrayList<>();
        for (JsonNode channel : channels.path("items")) {
            JsonNode snippet = channel.path("snippet");
            accounts.add(new PlatformAccount(required(channel, "id"), text(snippet, "customUrl"),
                    required(snippet, "title"), text(snippet.path("thumbnails").path("default"), "url"),
                    tokens.scopes()));
        }
        return accounts;
    }

    /** Access tokens last about an hour; the refresh token gets a new one. */
    @Override
    public TokenSet refresh(TokenSet tokens) {
        if (tokens.refreshToken() == null) {
            return tokens;
        }
        Instant now = Instant.now();
        JsonNode token = postForm(url(urls.tokenUrl(), "/token", Map.of()), Map.of("grant_type", "refresh_token",
                "refresh_token", tokens.refreshToken(), "client_id", appConfig.get("client_id"),
                "client_secret", appConfig.get("client_secret")));
        return new TokenSet(required(token, "access_token"), tokens.refreshToken(), now, expiry(now, token),
                tokens.scopes());
    }

    @Override
    public String start(JsonNode body, long size, String contentType, boolean notifySubscribers, TokenSet tokens) {
        List<String> parts = new ArrayList<>();
        body.forEachEntry((name, value) -> {
            if (value.isObject()) {
                parts.add(name);
            }
        });
        Map<String, String> query = new LinkedHashMap<>();
        query.put("uploadType", "resumable");
        query.put("part", String.join(",", parts));
        query.put("notifySubscribers", String.valueOf(notifySubscribers));
        URI uri = url(urls.apiUrl(), "/upload/youtube/v3/videos", query);
        ResponseEntity<String> response = execute(() -> http.post().uri(uri)
                .header("Authorization", "Bearer " + tokens.accessToken())
                .header("X-Upload-Content-Length", String.valueOf(size))
                .header("X-Upload-Content-Type", contentType)
                .contentType(MediaType.APPLICATION_JSON).body(body.toString())
                .retrieve().toEntity(String.class));
        URI location = response.getHeaders().getLocation();
        if (location == null) {
            throw new PlatformCallException("YouTube gave no upload address", null);
        }
        return location.toString();
    }

    /** A call without bytes, so it waits for its answer as long as any API call, not as long as a file piece. */
    @Override
    public ResumeState received(String uploadUri, long size, TokenSet tokens) {
        ResponseEntity<String> response = execute(() -> http.put().uri(URI.create(uploadUri))
                .header("Authorization", "Bearer " + tokens.accessToken())
                .header(HttpHeaders.CONTENT_RANGE, "bytes */" + size)
                .header(HttpHeaders.CONTENT_LENGTH, "0")
                .retrieve().toEntity(String.class));
        return resumeState(response, size);
    }

    @Override
    public ResumeState send(String uploadUri, InputStream bytes, long first, long last, long size, TokenSet tokens) {
        long length = last - first + 1;
        ResponseEntity<String> response = execute(() -> transfer.put().uri(URI.create(uploadUri))
                .header("Authorization", "Bearer " + tokens.accessToken())
                .header(HttpHeaders.CONTENT_RANGE, "bytes " + first + "-" + last + "/" + size)
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(new SizedStream(bytes, length))
                .retrieve().toEntity(String.class));
        return resumeState(response, size);
    }

    /** 308: Range says what YouTube has. 200 or 201: the file is complete and the body is the video. */
    private static ResumeState resumeState(ResponseEntity<String> response, long size) {
        int status = response.getStatusCode().value();
        if (status == 200 || status == 201) {
            return new ResumeState(size, required(parse(response.getBody()), "id"));
        }
        String range = response.getHeaders().getFirst(HttpHeaders.RANGE);
        if (status == 308) {
            long next = 0;
            if (range != null && range.contains("-")) {
                next = Long.parseLong(range.substring(range.lastIndexOf('-') + 1).trim()) + 1;
            }
            return new ResumeState(next, null);
        }
        throw new PlatformCallException("YouTube answered " + status + " to an upload", null);
    }

    @Override
    public void setCover(String videoId, InputStream image, long length, String contentType, TokenSet tokens) {
        URI uri = url(urls.apiUrl(), "/upload/youtube/v3/thumbnails/set", Map.of("videoId", videoId));
        execute(() -> transfer.post().uri(uri).header("Authorization", "Bearer " + tokens.accessToken())
                .contentType(MediaType.parseMediaType(contentType)).body(new SizedStream(image, length))
                .retrieve().toEntity(String.class));
    }

    /** The channel's videos, newest first: its uploads list, then the items of that list. */
    @Override
    public JsonNode uploads(Integer maxResults, String pageToken, TokenSet tokens) {
        JsonNode channel = get(url(urls.apiUrl(), "/youtube/v3/channels",
                Map.of("part", "contentDetails", "mine", "true")), tokens.accessToken());
        String list = channel.path("items").path(0).path("contentDetails").path("relatedPlaylists")
                .path("uploads").asString("");
        if (list.isBlank()) {
            throw new PlatformCallException("YouTube gave no uploads list for this channel", null);
        }
        Map<String, String> query = new LinkedHashMap<>();
        query.put("part", "snippet,status");
        query.put("playlistId", list);
        query.put("maxResults", String.valueOf(maxResults == null ? 25 : maxResults));
        if (pageToken != null && !pageToken.isBlank()) {
            query.put("pageToken", pageToken);
        }
        return get(url(urls.apiUrl(), "/youtube/v3/playlistItems", query), tokens.accessToken());
    }

    @Override
    public JsonNode video(String videoId, TokenSet tokens) {
        JsonNode found = get(url(urls.apiUrl(), "/youtube/v3/videos",
                Map.of("part", "snippet,status,processingDetails", "id", videoId)), tokens.accessToken());
        return found.path("items").path(0);
    }

    @Override
    public JsonNode update(String videoId, JsonNode body, TokenSet tokens) {
        ObjectNode send = JSON.createObjectNode();
        send.put("id", videoId);
        List<String> parts = new ArrayList<>();
        body.forEachEntry((name, value) -> {
            if (value.isObject()) {
                send.set(name, value);
                parts.add(name);
            }
        });
        URI uri = url(urls.apiUrl(), "/youtube/v3/videos", Map.of("part", String.join(",", parts)));
        return call(() -> http.put().uri(uri).header("Authorization", "Bearer " + tokens.accessToken())
                .contentType(MediaType.APPLICATION_JSON).body(send.toString()).retrieve().toEntity(String.class));
    }

    @Override
    public void delete(String videoId, TokenSet tokens) {
        URI uri = url(urls.apiUrl(), "/youtube/v3/videos", Map.of("id", videoId));
        execute(() -> http.delete().uri(uri).header("Authorization", "Bearer " + tokens.accessToken())
                .retrieve().toEntity(String.class));
    }
}
