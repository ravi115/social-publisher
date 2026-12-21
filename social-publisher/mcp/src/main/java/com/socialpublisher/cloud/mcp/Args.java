package com.socialpublisher.cloud.mcp;

import com.socialpublisher.cloud.api.InvalidRequestException;
import java.util.UUID;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/** Reads a tool's arguments; a wrong one is the same 400 the REST call gives. */
final class Args {
    private Args() {
    }

    static UUID uuid(ObjectNode args, String name) {
        String value = text(args, name);
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException e) {
            throw new InvalidRequestException("'" + name + "' is not a valid id");
        }
    }

    static String text(ObjectNode args, String name) {
        JsonNode node = args.get(name);
        if (node == null || node.isNull() || !node.isString() || node.asString().isBlank()) {
            throw new InvalidRequestException("'" + name + "' is required");
        }
        return node.asString();
    }

    static String optionalText(ObjectNode args, String name) {
        JsonNode node = args.get(name);
        if (node == null || node.isNull()) {
            return null;
        }
        if (!node.isString()) {
            throw new InvalidRequestException("'" + name + "' must be text");
        }
        return node.asString();
    }

    /** A whole number inside the limits, or the default when it is not given. */
    static int number(ObjectNode args, String name, int fallback, int min, int max) {
        JsonNode node = args.get(name);
        if (node == null || node.isNull()) {
            return fallback;
        }
        if (!node.isIntegralNumber() || node.asInt() < min || node.asInt() > max) {
            throw new InvalidRequestException("'" + name + "' must be a whole number from " + min + " to " + max);
        }
        return node.asInt();
    }

    static <E extends Enum<E>> E choice(ObjectNode args, String name, Class<E> type) {
        String value = optionalText(args, name);
        if (value == null) {
            return null;
        }
        for (E constant : type.getEnumConstants()) {
            if (constant.name().equalsIgnoreCase(value)) {
                return constant;
            }
        }
        throw new InvalidRequestException("'" + name + "' must be one of "
                + java.util.Arrays.stream(type.getEnumConstants()).map(Enum::name)
                        .collect(java.util.stream.Collectors.joining(", ")));
    }

    /** The platform's own body: every field except the ones named, then the fields of `extra` that are not set. */
    static ObjectNode body(ObjectNode args, String... without) {
        ObjectNode body = args.deepCopy();
        java.util.List.of(without).forEach(body::remove);
        body.remove("extra");
        JsonNode extra = args.get("extra");
        if (extra != null && !extra.isNull()) {
            if (!extra.isObject()) {
                throw new InvalidRequestException("'extra' must be an object");
            }
            extra.properties().forEach(e -> {
                if (!body.has(e.getKey())) {
                    body.set(e.getKey(), e.getValue());
                }
            });
        }
        return body;
    }
}
