package com.socialpublisher.cloud.mcp;

import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/** Builds the JSON Schema of a tool's fields. */
final class Schema {
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final ObjectNode properties = JSON.createObjectNode();
    private final List<String> required = new ArrayList<>();

    static Schema fields() {
        return new Schema();
    }

    Schema text(String name, boolean needed, String description) {
        return add(name, "string", needed, description);
    }

    Schema number(String name, boolean needed, String description) {
        return add(name, "integer", needed, description);
    }

    Schema flag(String name, boolean needed, String description) {
        return add(name, "boolean", needed, description);
    }

    Schema object(String name, boolean needed, String description) {
        ObjectNode node = property(name, "object", needed, description);
        node.put("additionalProperties", true);
        return this;
    }

    Schema list(String name, boolean needed, String description) {
        ObjectNode node = property(name, "array", needed, description);
        node.putObject("items");
        return this;
    }

    /** The tool takes any other field of the platform's own API, passed on unchanged. */
    Schema extra() {
        return object("extra", false, "Any other field the platform's API takes, passed on unchanged. It cannot replace a field above.");
    }

    Schema account() {
        return text("account_id", true, "The connected account's id, from list_accounts");
    }

    ObjectNode build() {
        ObjectNode schema = JSON.createObjectNode();
        schema.put("type", "object");
        schema.set("properties", properties);
        ArrayNode names = schema.putArray("required");
        required.forEach(names::add);
        if (required.isEmpty()) {
            schema.remove("required");
        }
        return schema;
    }

    private Schema add(String name, String type, boolean needed, String description) {
        property(name, type, needed, description);
        return this;
    }

    private ObjectNode property(String name, String type, boolean needed, String description) {
        ObjectNode node = properties.putObject(name);
        node.put("type", type);
        node.put("description", description);
        if (needed) {
            required.add(name);
        }
        return node;
    }
}
