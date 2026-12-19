package com.socialpublisher.cloud.impl.upload;

import com.socialpublisher.cloud.api.InvalidRequestException;
import java.net.URI;
import tools.jackson.databind.JsonNode;

/** The checks every platform's validator shares. Each failure names the field. */
public final class RequestFields {
    private RequestFields() {
    }

    public static String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isString() && !value.asString().isBlank() ? value.asString() : null;
    }

    public static void requireText(JsonNode node, String field) {
        if (text(node, field) == null) {
            throw new InvalidRequestException("'" + field + "' is required");
        }
    }

    public static void requireLink(JsonNode node, String field) {
        requireText(node, field);
        link(node, field);
    }

    /** If the field is present it must be an HTTPS link. */
    public static void link(JsonNode node, String field) {
        String value = text(node, field);
        if (value == null) {
            if (node.has(field) && !node.path(field).isNull()) {
                throw new InvalidRequestException("'" + field + "' must be an HTTPS link");
            }
            return;
        }
        try {
            URI uri = URI.create(value);
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null) {
                throw new IllegalArgumentException();
            }
        } catch (IllegalArgumentException e) {
            throw new InvalidRequestException("'" + field + "' must be an HTTPS link");
        }
    }

    public static void exactlyOne(JsonNode node, String where, String first, String second) {
        boolean a = text(node, first) != null;
        boolean b = text(node, second) != null;
        if (a == b) {
            throw new InvalidRequestException(where + "send exactly one of '" + first + "' or '" + second + "'");
        }
        link(node, first);
        link(node, second);
    }
}
