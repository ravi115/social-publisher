package com.socialpublisher.cloud.impl.upload;

import com.socialpublisher.cloud.api.InvalidRequestException;
import java.net.URI;
import tools.jackson.databind.JsonNode;

/** The checks every platform's validator shares. Each failure names the field. */
@org.springframework.stereotype.Component
public class RequestFields {
    private final boolean httpsOnly;

    public RequestFields(com.socialpublisher.cloud.impl.config.UploadProperties properties) {
        this.httpsOnly = properties.requireHttps();
    }

    /** The address of a file link: http or https with a host. Used when the link is read. */
    public static URI address(String url) {
        URI uri;
        try {
            uri = URI.create(url);
        } catch (IllegalArgumentException e) {
            throw new InvalidRequestException("The file link is not a valid address");
        }
        String scheme = uri.getScheme();
        if (scheme == null || !(scheme.equalsIgnoreCase("https") || scheme.equalsIgnoreCase("http"))
                || uri.getHost() == null) {
            throw new InvalidRequestException("The file link must be an http or https address");
        }
        return uri;
    }

    public String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isString() && !value.asString().isBlank() ? value.asString() : null;
    }

    public void requireText(JsonNode node, String field) {
        if (text(node, field) == null) {
            throw new InvalidRequestException("'" + field + "' is required");
        }
    }

    public void requireLink(JsonNode node, String field) {
        requireText(node, field);
        link(node, field);
    }

    /** If the field is present it must be an HTTPS link. */
    public void link(JsonNode node, String field) {
        String value = text(node, field);
        if (value == null) {
            if (node.has(field) && !node.path(field).isNull()) {
                throw new InvalidRequestException("'" + field + "' must be an HTTPS link");
            }
            return;
        }
        try {
            URI uri = URI.create(value);
            boolean secure = "https".equalsIgnoreCase(uri.getScheme())
                    || (!httpsOnly && "http".equalsIgnoreCase(uri.getScheme()));
            if (!secure || uri.getHost() == null) {
                throw new IllegalArgumentException();
            }
        } catch (IllegalArgumentException e) {
            throw new InvalidRequestException("'" + field + "' must be an HTTPS link");
        }
    }

    public void exactlyOne(JsonNode node, String where, String first, String second) {
        boolean a = text(node, first) != null;
        boolean b = text(node, second) != null;
        if (a == b) {
            throw new InvalidRequestException(where + "send exactly one of '" + first + "' or '" + second + "'");
        }
        link(node, first);
        link(node, second);
    }
}
