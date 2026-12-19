package com.socialpublisher.cloud.impl.client;

import com.socialpublisher.cloud.api.PlatformAccount;
import com.socialpublisher.cloud.api.PlatformCallException;
import com.socialpublisher.cloud.api.linkedin.FileTarget;
import com.socialpublisher.cloud.api.linkedin.LinkedInPublisher;
import com.socialpublisher.cloud.api.linkedin.Part;
import com.socialpublisher.cloud.api.linkedin.VideoTarget;
import java.io.InputStream;
import java.util.ArrayList;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.core.io.ByteArrayResource;
import tools.jackson.databind.node.ObjectNode;
import com.socialpublisher.cloud.api.PlatformUrls;
import com.socialpublisher.cloud.api.TokenSet;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

public class LinkedInClient extends AbstractPlatformClient implements LinkedInPublisher {
    public LinkedInClient(Map<String, String> appConfig, PlatformUrls urls, RestClient http) {
        this(appConfig, urls, http, http);
    }

    public LinkedInClient(Map<String, String> appConfig, PlatformUrls urls, RestClient http, RestClient transfer) {
        super(appConfig, urls, http, transfer);
    }

    @Override
    public List<String> requiredPermissions() {
        return List.of("openid", "profile", "w_member_social");
    }

    @Override
    public String authorizationUrl(String state, String redirectUri) {
        Map<String, String> query = new LinkedHashMap<>();
        query.put("response_type", "code");
        query.put("client_id", appConfig.get("client_id"));
        query.put("redirect_uri", redirectUri);
        query.put("scope", appConfig.get("scope"));
        query.put("state", state);
        return url(urls.authorizeUrl(), "/oauth/v2/authorization", query).toString();
    }

    @Override
    public TokenSet exchangeCode(String code, String redirectUri) {
        Instant now = Instant.now();
        JsonNode token = postForm(url(urls.tokenUrl(), "/oauth/v2/accessToken", Map.of()), Map.of(
                "grant_type", "authorization_code", "code", code, "redirect_uri", redirectUri,
                "client_id", appConfig.get("client_id"), "client_secret", appConfig.get("client_secret")));
        return new TokenSet(required(token, "access_token"), text(token, "refresh_token"), now,
                expiry(now, token), scopes(text(token, "scope")));
    }

    @Override
    public List<PlatformAccount> accounts(TokenSet tokens) {
        JsonNode user = get(url(urls.apiUrl(), "/v2/userinfo", Map.of()), tokens.accessToken());
        return List.of(new PlatformAccount(required(user, "sub"), null, required(user, "name"),
                text(user, "picture"), tokens.scopes()));
    }

    private RestClient.RequestBodySpec rest(HttpMethod method, URI uri, TokenSet tokens) {
        return http.method(method).uri(uri).header("Authorization", "Bearer " + tokens.accessToken())
                .header("Linkedin-Version", appConfig.get("Linkedin-Version"))
                .header("X-Restli-Protocol-Version", appConfig.get("X-Restli-Protocol-Version"));
    }

    private URI rest(String path, Map<String, String> query) {
        return url(urls.apiUrl(), path, query);
    }

    /** A URN in a path has its colons encoded, as LinkedIn documents. */
    private URI restUrn(String path, String urn) {
        return URI.create(urls.apiUrl().toString().replaceAll("/+$", "") + path + "/"
                + URLEncoder.encode(urn, StandardCharsets.UTF_8));
    }

    private JsonNode init(String path, ObjectNode request, TokenSet tokens) {
        ObjectNode body = JSON.createObjectNode();
        body.set("initializeUploadRequest", request);
        return call(() -> rest(HttpMethod.POST, rest(path, Map.of("action", "initializeUpload")), tokens)
                .contentType(MediaType.APPLICATION_JSON).body(body.toString()).retrieve().toEntity(String.class))
                .path("value");
    }

    @Override
    public FileTarget initImage(String ownerUrn, TokenSet tokens) {
        JsonNode v = init("/rest/images", JSON.createObjectNode().put("owner", ownerUrn), tokens);
        return new FileTarget(required(v, "image"), required(v, "uploadUrl"));
    }

    @Override
    public FileTarget initDocument(String ownerUrn, TokenSet tokens) {
        JsonNode v = init("/rest/documents", JSON.createObjectNode().put("owner", ownerUrn), tokens);
        return new FileTarget(required(v, "document"), required(v, "uploadUrl"));
    }

    @Override
    public VideoTarget initVideo(String ownerUrn, long size, boolean cover, boolean captions, TokenSet tokens) {
        ObjectNode request = JSON.createObjectNode().put("owner", ownerUrn).put("fileSizeBytes", size)
                .put("uploadThumbnail", cover).put("uploadCaptions", captions);
        JsonNode v = init("/rest/videos", request, tokens);
        List<Part> parts = new ArrayList<>();
        for (JsonNode p : v.path("uploadInstructions")) {
            parts.add(new Part(p.path("firstByte").asLong(), p.path("lastByte").asLong(), required(p, "uploadUrl"),
                    null));
        }
        return new VideoTarget(required(v, "video"), v.path("uploadToken").asString(""), parts,
                text(v, "thumbnailUploadUrl"), text(v, "captionsUploadUrl"));
    }

    @Override
    public String put(String uploadUrl, InputStream bytes, long length, String mode, TokenSet tokens) {
        var request = transfer.put().uri(URI.create(uploadUrl));
        switch (mode) {
            case "FILE" -> request.header("Authorization", "Bearer " + tokens.accessToken());
            case "THUMBNAIL" -> request.header("media-type-family", "STILLIMAGE");
            default -> {
            }
        }
        ResponseEntity<String> response = execute(() -> request.contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(new SizedStream(bytes, length)).retrieve().toEntity(String.class));
        return response.getHeaders().getFirst("ETag");
    }

    @Override
    public void putCaptions(String captionsUrl, InputStream srt, long length, TokenSet tokens) {
        try {
            HttpHeaders json = new HttpHeaders();
            json.setContentType(MediaType.APPLICATION_JSON);
            LinkedMultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
            form.add("metadata", new HttpEntity<>("{\"format\":\"SRT\",\"locale\":{\"language\":\"EN\","
                    + "\"country\":\"US\",\"variant\":\"AMERICAN\"}}", json));
            form.add("file", new ByteArrayResource(srt.readAllBytes()) {
                @Override
                public String getFilename() {
                    return "captions.srt";
                }
            });
            execute(() -> transfer.post().uri(URI.create(captionsUrl)).contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(form).retrieve().toEntity(String.class));
        } catch (java.io.IOException e) {
            throw PlatformCallException.network("The captions file could not be read", e);
        }
    }

    @Override
    public void finishVideo(String videoUrn, String uploadToken, List<String> etags, TokenSet tokens) {
        ObjectNode finish = JSON.createObjectNode().put("video", videoUrn).put("uploadToken", uploadToken);
        etags.forEach(finish.putArray("uploadedPartIds")::add);
        ObjectNode body = JSON.createObjectNode();
        body.set("finalizeUploadRequest", finish);
        execute(() -> rest(HttpMethod.POST, rest("/rest/videos", Map.of("action", "finalizeUpload")), tokens)
                .contentType(MediaType.APPLICATION_JSON).body(body.toString()).retrieve().toEntity(String.class));
    }

    @Override
    public String videoStatus(String videoUrn, TokenSet tokens) {
        return required(call(() -> rest(HttpMethod.GET, restUrn("/rest/videos", videoUrn), tokens)
                .retrieve().toEntity(String.class)), "status");
    }

    @Override
    public String createPost(JsonNode body, TokenSet tokens) {
        ResponseEntity<String> response = execute(() -> rest(HttpMethod.POST, rest("/rest/posts", Map.of()), tokens)
                .contentType(MediaType.APPLICATION_JSON).body(body.toString()).retrieve().toEntity(String.class));
        String id = response.getHeaders().getFirst("x-restli-id");
        if (id == null || id.isBlank()) {
            throw new PlatformCallException("LinkedIn gave no post ID", null);
        }
        return id;
    }

    @Override
    public JsonNode post(String postUrn, TokenSet tokens) {
        return call(() -> rest(HttpMethod.GET, restUrn("/rest/posts", postUrn), tokens).retrieve()
                .toEntity(String.class));
    }

    @Override
    public void changePost(String postUrn, JsonNode set, TokenSet tokens) {
        ObjectNode patch = JSON.createObjectNode();
        patch.putObject("patch").set("$set", set);
        execute(() -> rest(HttpMethod.POST, restUrn("/rest/posts", postUrn), tokens)
                .header("X-RestLi-Method", "PARTIAL_UPDATE").contentType(MediaType.APPLICATION_JSON)
                .body(patch.toString()).retrieve().toEntity(String.class));
    }

    @Override
    public void deletePost(String postUrn, TokenSet tokens) {
        execute(() -> rest(HttpMethod.DELETE, restUrn("/rest/posts", postUrn), tokens)
                .header("X-RestLi-Method", "DELETE").retrieve().toEntity(String.class));
    }
}
