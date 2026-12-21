package com.socialpublisher.cloud.mcp;

import com.socialpublisher.cloud.api.PlatformType;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/** One tool: its name, what the model reads, its fields, its safety hints and the call it makes. */
record McpTool(String name, PlatformType platform, String description, ObjectNode inputSchema, Hint hint,
               Handler handler) {

    /** What the client may assume about a tool. */
    enum Hint { READ_ONLY, WRITE, CHANGE, DELETE }

    @FunctionalInterface
    interface Handler {
        JsonNode call(ObjectNode arguments);
    }
}
