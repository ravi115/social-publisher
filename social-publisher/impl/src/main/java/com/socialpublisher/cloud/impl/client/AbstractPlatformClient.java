package com.socialpublisher.cloud.impl.client;

import com.socialpublisher.cloud.api.PlatformCallException;
import com.socialpublisher.cloud.api.PlatformClient;
import com.socialpublisher.cloud.api.PlatformUrls;
import java.net.URI;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** What the three clients share. */
abstract class AbstractPlatformClient implements PlatformClient {
    private static final JsonMapper JSON = JsonMapper.builder().build();

    protected final Map<String, String> appConfig;
    protected final PlatformUrls urls;
    protected final RestClient http;

    AbstractPlatformClient(Map<String, String> appConfig, PlatformUrls urls, RestClient http) {
        this.appConfig = appConfig;
        this.urls = urls;
        this.http = http;
    }

    /** Builds an encoded URL; values are never read as templates. */
    protected static URI url(URI base, String path, Map<String, String> query) {
        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(base.toString()).path(path);
        query.keySet().forEach(name -> builder.queryParam(name, "{" + name + "}"));
        return builder.encode().buildAndExpand(query).toUri();
    }

    protected JsonNode get(URI uri, String bearer) {
        return call(() -> {
            var request = http.get().uri(uri);
            if (bearer != null) {
                request.header("Authorization", "Bearer " + bearer);
            }
            return request.retrieve().body(String.class);
        });
    }

    protected JsonNode postForm(URI uri, Map<String, String> fields) {
        var form = new LinkedMultiValueMap<String, String>();
        fields.forEach(form::add);
        return call(() -> http.post().uri(uri).contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form)
                .retrieve().body(String.class));
    }

    /** Platforms label JSON as text/javascript or text/plain, so the body is read as text and parsed here. */
    private JsonNode call(Supplier<String> request) {
        try {
            String body = request.get();
            if (body == null || body.isBlank()) {
                throw new PlatformCallException("The platform sent an empty answer", null);
            }
            return JSON.readTree(body);
        } catch (RestClientException | JacksonException e) {
            throw new PlatformCallException("The platform call failed", e);
        }
    }

    protected static String required(JsonNode node, String field) {
        String value = text(node, field);
        if (value == null) {
            throw new PlatformCallException("The platform answer has no " + field, null);
        }
        return value;
    }

    protected static String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isMissingNode() || value.isNull() || value.asString().isBlank() ? null : value.asString();
    }

    protected static Instant expiry(Instant issuedAt, JsonNode token) {
        long seconds = token.path("expires_in").asLong(0);
        return seconds > 0 ? issuedAt.plusSeconds(seconds) : null;
    }

    /** Scopes arrive separated by spaces (Google) or commas (LinkedIn). */
    protected static List<String> scopes(String value) {
        return value == null ? List.of() : Arrays.stream(value.split("[ ,]+")).filter(s -> !s.isBlank()).toList();
    }
}
