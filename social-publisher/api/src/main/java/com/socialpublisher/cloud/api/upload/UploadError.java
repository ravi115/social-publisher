package com.socialpublisher.cloud.api.upload;

import com.socialpublisher.cloud.api.PlatformCallException;
import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Why an upload failed, small on purpose: stored in a column of 2,000 characters, so every text is cut before the
 * JSON is written and it is always valid JSON. Never holds a stack trace or exception text.
 */
public record UploadError(ErrorSource source, int status, String detail, Map<String, Object> platformError) {
    public static final int MAX_LENGTH = 2000;
    static final int DETAIL = 500;
    static final int FIELD = 300;
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Set<String> KEEP = Set.of("message", "type", "code", "error_subcode", "error_user_title",
            "error_user_msg", "fbtrace_id", "reason", "service_error_code");

    public UploadError {
        detail = cut(detail, DETAIL);
        platformError = platformError == null ? Map.of() : platformError;
    }

    /** Turns what a step caught into the error that is stored. */
    public static UploadError of(Throwable cause) {
        if (cause instanceof PlatformCallException e && e.platformStatus() > 0) {
            return new UploadError(ErrorSource.PLATFORM, e.platformStatus(), e.userMessage(), keep(e.platformBody()));
        }
        if (cause instanceof PlatformCallException e && e.isNetwork()) {
            return new UploadError(ErrorSource.NETWORK, 0, "The platform did not answer in time", null);
        }
        if (isNetwork(cause)) {
            return new UploadError(ErrorSource.NETWORK, 0, "The platform did not answer in time", null);
        }
        return new UploadError(ErrorSource.SERVICE, 0, "Internal error while posting", null);
    }

    public static UploadError service(String detail) {
        return new UploadError(ErrorSource.SERVICE, 0, detail, null);
    }

    private static boolean isNetwork(Throwable t) {
        for (; t != null; t = t.getCause()) {
            if (t instanceof SocketTimeoutException || t instanceof HttpTimeoutException || t instanceof IOException) {
                return true;
            }
        }
        return false;
    }

    /** Only the known small fields, each cut; a body that is not a JSON object gives nothing. */
    static Map<String, Object> keep(JsonNode body) {
        Map<String, Object> kept = new LinkedHashMap<>();
        if (body == null || !body.isObject()) {
            return kept;
        }
        JsonNode source = body.has("error") && body.get("error").isObject() ? body.get("error") : body;
        for (String name : KEEP) {
            JsonNode value = source.get(name);
            if (value != null && value.isValueNode() && !value.isNull()) {
                kept.put(name, value.isNumber() ? value.numberValue() : cut(value.asString(), FIELD));
            }
        }
        JsonNode errors = source.get("errors");
        if (errors != null && errors.isArray() && !errors.isEmpty() && errors.get(0).hasNonNull("reason")) {
            kept.put("reason", cut(errors.get(0).get("reason").asString(), FIELD));
        }
        if (!kept.containsKey("message") && source.hasNonNull("message")) {
            kept.put("message", cut(source.get("message").asString(), FIELD));
        }
        return kept;
    }

    public String toJson() {
        String json = write(this.platformError);
        if (json.length() > MAX_LENGTH) {
            Map<String, Object> small = new LinkedHashMap<>();
            for (String name : new String[] {"code", "message"}) {
                if (platformError.containsKey(name)) {
                    small.put(name, platformError.get(name));
                }
            }
            json = write(small);
        }
        return json;
    }

    private String write(Map<String, Object> platform) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("source", source.name());
        out.put("status", status);
        out.put("detail", detail);
        if (!platform.isEmpty()) {
            out.put("platform_error", platform);
        }
        String json = JSON.writeValueAsString(out);
        if (json.length() > MAX_LENGTH) {
            out.remove("platform_error");
            out.put("detail", cut(detail, 200));
            json = JSON.writeValueAsString(out);
        }
        return json;
    }

    public static UploadError fromJson(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        JsonNode node = JSON.readTree(json);
        Map<String, Object> platform = new LinkedHashMap<>();
        node.path("platform_error").forEachEntry((k, v) -> platform.put(k, v.isNumber() ? v.numberValue() : v.asString()));
        return new UploadError(ErrorSource.valueOf(node.path("source").asString("SERVICE")),
                node.path("status").asInt(0), node.path("detail").asString(""), platform);
    }

    static String cut(String text, int max) {
        if (text == null) {
            return "";
        }
        return text.length() <= max ? text : text.substring(0, max - 3) + "...";
    }
}
