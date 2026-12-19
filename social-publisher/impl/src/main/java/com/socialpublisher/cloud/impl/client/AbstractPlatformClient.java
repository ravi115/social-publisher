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
import org.springframework.http.ResponseEntity;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** What the three clients share. */
abstract class AbstractPlatformClient implements PlatformClient {
    protected static final JsonMapper JSON = JsonMapper.builder().build();

    protected final Map<String, String> appConfig;
    protected final PlatformUrls urls;
    /** API calls. */
    protected final RestClient http;
    /** File bytes: longer timeout, same connection pool. */
    protected final RestClient transfer;

    AbstractPlatformClient(Map<String, String> appConfig, PlatformUrls urls, RestClient http, RestClient transfer) {
        this.appConfig = appConfig;
        this.urls = urls;
        this.http = http;
        this.transfer = transfer;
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
            return request.retrieve().toEntity(String.class);
        });
    }

    protected JsonNode postForm(URI uri, Map<String, String> fields) {
        var form = new LinkedMultiValueMap<String, String>();
        fields.forEach(form::add);
        return call(() -> http.post().uri(uri).contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form)
                .retrieve().toEntity(String.class));
    }

    /** Runs a call and returns the answer's JSON; a platform error or no answer becomes a PlatformCallException. */
    protected JsonNode call(Supplier<ResponseEntity<String>> request) {
        ResponseEntity<String> response = execute(request);
        return parse(response.getBody());
    }

    /** Runs a call and maps every failure; platforms label JSON as text/javascript, so bodies are read as text. */
    protected ResponseEntity<String> execute(Supplier<ResponseEntity<String>> request) {
        try {
            return request.get();
        } catch (RestClientResponseException e) {
            throw platformError(e);
        } catch (ResourceAccessException e) {
            throw PlatformCallException.network("The platform did not answer", e);
        } catch (RestClientException e) {
            throw new PlatformCallException("The platform call failed", e);
        }
    }

    protected static JsonNode parse(String body) {
        try {
            if (body == null || body.isBlank()) {
                throw new PlatformCallException("The platform sent an empty answer", null);
            }
            return JSON.readTree(body);
        } catch (JacksonException e) {
            throw new PlatformCallException("The platform call failed", e);
        }
    }

    /** The platform's refusal: its status, its JSON body when it has one, and its own message. */
    private static PlatformCallException platformError(RestClientResponseException e) {
        JsonNode body = null;
        try {
            String text = e.getResponseBodyAsString();
            if (text != null && text.trim().startsWith("{")) {
                body = JSON.readTree(text);
            }
        } catch (JacksonException ignored) {
            // not JSON: nothing is kept of it
        }
        return new PlatformCallException("The platform refused the call", e, e.getStatusCode().value(), body,
                userMessage(body), false);
    }

    /** Meta: error_user_msg or message; Google: error.message; LinkedIn: message. */
    private static String userMessage(JsonNode body) {
        if (body == null) {
            return null;
        }
        JsonNode error = body.path("error");
        for (JsonNode n : new JsonNode[] {error, body}) {
            for (String field : new String[] {"error_user_msg", "message", "error_description"}) {
                if (n.isObject() && n.hasNonNull(field) && n.get(field).isString()) {
                    return n.get(field).asString();
                }
            }
        }
        return error.isString() ? error.asString() : null;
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
