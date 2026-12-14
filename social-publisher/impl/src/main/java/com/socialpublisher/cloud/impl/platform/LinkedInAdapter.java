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
import java.io.RandomAccessFile;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.UriUtils;

/** Posts to the signed-in member's personal profile (scope w_member_social). */
@Component
public class LinkedInAdapter implements PlatformAdapter {
    private static final Logger log = LoggerFactory.getLogger(LinkedInAdapter.class);
    private static final String REST = "https://api.linkedin.com/rest";
    private final RestClient http;
    private final AppProperties.Client client;

    public LinkedInAdapter(RestClient http, AppProperties properties) {
        this.http = http;
        this.client = properties.linkedin();
    }

    public Platform platform() {
        return Platform.LINKEDIN;
    }

    public boolean configured() {
        return client.configured();
    }

    public String authorizationUrl(String state, String redirectUri) {
        return UriComponentsBuilder.fromUriString("https://www.linkedin.com/oauth/v2/authorization")
                .queryParam("response_type", "code")
                .queryParam("client_id", client.clientId())
                .queryParam("redirect_uri", redirectUri)
                .queryParam("scope", "openid profile w_member_social")
                .queryParam("state", state)
                .encode().toUriString();
    }

    public TokenSet exchangeCode(String code, String redirectUri) {
        return token(Http.form("grant_type", "authorization_code", "code", code, "redirect_uri", redirectUri,
                "client_id", client.clientId(), "client_secret", client.clientSecret()), null);
    }

    public TokenSet refresh(TokenSet current) {
        if (current.refreshToken() == null) throw new IllegalStateException("LinkedIn token expired, reconnect the account");
        return token(Http.form("grant_type", "refresh_token", "refresh_token", current.refreshToken(),
                "client_id", client.clientId(), "client_secret", client.clientSecret()), current.refreshToken());
    }

    private TokenSet token(Object form, String previousRefresh) {
        return Http.tokens(http.post().uri("https://www.linkedin.com/oauth/v2/accessToken")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve().body(Map.class), previousRefresh);
    }

    public Duration refreshWindow() {
        return Duration.ofDays(7);
    }

    public Profile profile(TokenSet tokens) {
        Map<?, ?> body = http.get().uri("https://api.linkedin.com/v2/userinfo")
                .headers(h -> h.setBearerAuth(tokens.accessToken())).retrieve().body(Map.class);
        return new Profile(Http.string(body, "sub"), Http.string(body, "name"));
    }

    public void validate(PublishCommand command) {
        boolean hasText = command.caption() != null && !command.caption().isBlank();
        if (command.file() == null && !hasText) throw new IllegalArgumentException("LinkedIn needs a caption or a file");
        if (command.file() != null && !command.isVideo() && !command.isImage()) {
            throw new IllegalArgumentException("LinkedIn supports image or video files");
        }
        if (hasText && command.caption().length() > 3000) throw new IllegalArgumentException("Caption is over 3000 characters");
    }

    public String publish(TokenSet tokens, Profile account, PublishCommand command) {
        String author = "urn:li:person:" + account.externalId();
        var post = new LinkedHashMap<String, Object>();
        post.put("author", author);
        post.put("commentary", escape(command.caption()));
        post.put("visibility", "PUBLIC");
        post.put("distribution", Map.of("feedDistribution", "MAIN_FEED",
                "targetEntities", List.of(), "thirdPartyDistributionChannels", List.of()));
        post.put("lifecycleState", "PUBLISHED");
        post.put("isReshareDisabledByAuthor", false);
        if (command.file() != null) {
            String media = command.isImage() ? uploadImage(tokens, author, command) : uploadVideo(tokens, author, command);
            post.put("content", Map.of("media",
                    command.title() == null ? Map.of("id", media) : Map.of("id", media, "title", command.title())));
        }
        log.info("Creating LinkedIn post");
        String id = http.post().uri(REST + "/posts").headers(h -> restHeaders(h, tokens))
                .contentType(MediaType.APPLICATION_JSON).body(post)
                .retrieve().toBodilessEntity().getHeaders().getFirst("x-restli-id");
        if (id == null) throw new IllegalStateException("LinkedIn did not return a post id");
        return id;
    }

    private String uploadImage(TokenSet tokens, String author, PublishCommand command) {
        log.info("Uploading image to LinkedIn");
        Map<?, ?> value = initialize(tokens, "images", Map.of("owner", author));
        http.put().uri(URI.create(Http.string(value, "uploadUrl")))
                .headers(h -> h.setBearerAuth(tokens.accessToken()))
                .contentType(MediaType.APPLICATION_OCTET_STREAM).body(new FileSystemResource(command.file()))
                .retrieve().toBodilessEntity();
        return Http.string(value, "image");
    }

    private String uploadVideo(TokenSet tokens, String author, PublishCommand command) {
        try (var file = new RandomAccessFile(command.file().toFile(), "r")) {
            Map<?, ?> value = initialize(tokens, "videos", Map.of("owner", author, "fileSizeBytes", file.length(),
                    "uploadCaptions", false, "uploadThumbnail", false));
            var etags = new ArrayList<String>();
            log.info("Uploading {} bytes of video to LinkedIn", file.length());
            for (Object item : (List<?>) value.get("uploadInstructions")) {
                Map<?, ?> part = (Map<?, ?>) item;
                long first = ((Number) part.get("firstByte")).longValue();
                byte[] chunk = new byte[Math.toIntExact(((Number) part.get("lastByte")).longValue() - first + 1)];
                file.seek(first);
                file.readFully(chunk);
                etags.add(http.put().uri(URI.create(Http.string(part, "uploadUrl")))
                        .contentType(MediaType.APPLICATION_OCTET_STREAM).body(chunk)
                        .retrieve().toBodilessEntity().getHeaders().getETag());
            }
            String urn = Http.string(value, "video");
            http.post().uri(REST + "/videos?action=finalizeUpload").headers(h -> restHeaders(h, tokens))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("finalizeUploadRequest", Map.of("video", urn,
                            "uploadToken", value.get("uploadToken") == null ? "" : value.get("uploadToken"),
                            "uploadedPartIds", etags)))
                    .retrieve().toBodilessEntity();
            URI status = URI.create(REST + "/videos/" + UriUtils.encodePathSegment(urn, StandardCharsets.UTF_8));
            log.info("Waiting for LinkedIn to process {}", urn);
            Http.await("LinkedIn video processing", () -> {
                Object state = http.get().uri(status).headers(h -> restHeaders(h, tokens))
                        .retrieve().body(Map.class).get("status");
                if ("PROCESSING_FAILED".equals(state)) throw new IllegalStateException("LinkedIn could not process the video");
                return "AVAILABLE".equals(state);
            });
            return urn;
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read upload", e);
        }
    }

    private Map<?, ?> initialize(TokenSet tokens, String kind, Map<String, Object> request) {
        Map<?, ?> body = http.post().uri(REST + "/" + kind + "?action=initializeUpload")
                .headers(h -> restHeaders(h, tokens)).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("initializeUploadRequest", request)).retrieve().body(Map.class);
        return (Map<?, ?>) body.get("value");
    }

    private void restHeaders(HttpHeaders headers, TokenSet tokens) {
        headers.setBearerAuth(tokens.accessToken());
        headers.set("LinkedIn-Version", client.apiVersion());
        headers.set("X-Restli-Protocol-Version", "2.0.0");
    }

    /** LinkedIn's commentary format reserves these characters. '#' is left so hashtags still work. */
    static String escape(String text) {
        return text == null ? "" : text.replaceAll("([\\\\|{}@\\[\\]()<>*_~])", "\\\\$1");
    }
}
