package com.socialpublisher.cloud.mcp;

import com.socialpublisher.cloud.api.PlatformDescriptor;
import com.socialpublisher.cloud.api.PlatformService;
import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.rest.ProblemMapper;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * The stateless MCP protocol (Streamable HTTP, JSON-RPC over POST): no session is kept, so any replica answers any call.
 * Which tools exist is read on every call: the common ones and those of the platforms that are registered and enabled.
 */
@Component
class McpProtocol {
    private static final Logger log = LoggerFactory.getLogger(McpProtocol.class);
    static final List<String> VERSIONS = List.of("2025-11-25", "2025-06-18", "2025-03-26", "2024-11-05");
    private static final String INSTRUCTIONS = "Posts to YouTube, LinkedIn and Instagram. Call list_accounts first: every "
            + "other tool needs an account_id. A post tool answers at once with an upload_id; call get_upload until the "
            + "status is PUBLISHED or FAILED. Posting twice posts twice.";

    private final JsonMapper json;
    private final ToolCatalog catalog;
    private final PlatformService platforms;

    McpProtocol(JsonMapper json, ToolCatalog catalog, PlatformService platforms) {
        this.json = json;
        this.catalog = catalog;
        this.platforms = platforms;
    }

    /** The platforms whose tools are offered: registered and enabled. */
    Set<PlatformType> active() {
        return platforms.listSupported().stream()
                .filter(d -> d.registered() && Boolean.TRUE.equals(d.enabled()))
                .map(PlatformDescriptor::platform).collect(Collectors.toSet());
    }

    /** The answer to one JSON-RPC message, or empty for a notification or a response (HTTP 202). */
    Optional<ObjectNode> handle(JsonNode message, PlatformType only) {
        if (!message.isObject()) {
            return Optional.of(error(null, -32600, "Invalid request"));
        }
        JsonNode id = message.get("id");
        JsonNode method = message.get("method");
        if (method == null || !method.isString()) {
            // A response from the client, or nonsense: nothing to answer.
            return message.has("result") || message.has("error") ? Optional.empty()
                    : Optional.of(error(id, -32600, "Invalid request"));
        }
        if (id == null || id.isNull()) {
            return Optional.empty();
        }
        JsonNode params = message.get("params");
        return Optional.of(switch (method.asString()) {
            case "initialize" -> result(id, initialize(params));
            case "ping" -> result(id, json.createObjectNode());
            case "tools/list" -> result(id, list(only));
            case "tools/call" -> call(id, params, only);
            default -> error(id, -32601, "Method not found: " + method.asString());
        });
    }

    private ObjectNode initialize(JsonNode params) {
        String asked = params != null && params.has("protocolVersion") ? params.get("protocolVersion").asString() : "";
        ObjectNode result = json.createObjectNode();
        result.put("protocolVersion", VERSIONS.contains(asked) ? asked : VERSIONS.get(1));
        result.putObject("capabilities").putObject("tools").put("listChanged", false);
        result.putObject("serverInfo").put("name", "social-publisher").put("version", version());
        result.put("instructions", INSTRUCTIONS);
        return result;
    }

    private ObjectNode list(PlatformType only) {
        ArrayNode array = json.createArrayNode();
        visible(only).forEach(tool -> array.add(describe(tool)));
        ObjectNode result = json.createObjectNode();
        result.set("tools", array);
        return result;
    }

    private ObjectNode call(JsonNode id, JsonNode params, PlatformType only) {
        String name = params != null && params.has("name") && params.get("name").isString()
                ? params.get("name").asString() : null;
        McpTool tool = name == null ? null : visible(only).stream().filter(t -> t.name().equals(name)).findFirst().orElse(null);
        if (tool == null) {
            return error(id, -32602, "Unknown tool: " + name);
        }
        JsonNode given = params.get("arguments");
        if (given != null && !given.isNull() && !given.isObject()) {
            return error(id, -32602, "'arguments' must be an object");
        }
        ObjectNode arguments = given == null || given.isNull() ? json.createObjectNode() : (ObjectNode) given;
        ObjectNode result = json.createObjectNode();
        try {
            result.set("content", content(json.writeValueAsString(tool.handler().call(arguments))));
            result.put("isError", false);
        } catch (Exception e) {
            log.debug("Tool {} failed", name, e);
            result.set("content", content(json.writeValueAsString(problem(ProblemMapper.of(e)))));
            result.put("isError", true);
        }
        return result(id, result);
    }

    /** The common tools, and those of every active platform, or of one when the call came to /mcp/{platform}. */
    private List<McpTool> visible(PlatformType only) {
        Set<PlatformType> active = active();
        return catalog.all().stream()
                .filter(t -> t.platform() == null
                        || (active.contains(t.platform()) && (only == null || only == t.platform())))
                .toList();
    }

    private ObjectNode describe(McpTool tool) {
        ObjectNode node = json.createObjectNode();
        node.put("name", tool.name());
        node.put("description", tool.description());
        node.set("inputSchema", tool.inputSchema());
        ObjectNode hints = node.putObject("annotations");
        hints.put("readOnlyHint", tool.hint() == McpTool.Hint.READ_ONLY);
        if (tool.hint() != McpTool.Hint.READ_ONLY) {
            hints.put("destructiveHint", tool.hint() == McpTool.Hint.DELETE);
            hints.put("idempotentHint", tool.hint() == McpTool.Hint.CHANGE);
        }
        hints.put("openWorldHint", true);
        return node;
    }

    /** The REST error body: status, detail and, for a platform's refusal, source, platform_status and platform_error. */
    private ObjectNode problem(ProblemDetail problem) {
        ObjectNode node = json.createObjectNode();
        node.put("status", problem.getStatus());
        node.put("detail", problem.getDetail());
        if (problem.getProperties() != null) {
            problem.getProperties().forEach((k, v) -> node.set(k, json.valueToTree(v)));
        }
        return node;
    }

    private ArrayNode content(String text) {
        ArrayNode array = json.createArrayNode();
        array.addObject().put("type", "text").put("text", text);
        return array;
    }

    private ObjectNode result(JsonNode id, JsonNode result) {
        ObjectNode node = json.createObjectNode();
        node.put("jsonrpc", "2.0");
        node.set("id", id);
        node.set("result", result);
        return node;
    }

    ObjectNode error(JsonNode id, int code, String message) {
        ObjectNode node = json.createObjectNode();
        node.put("jsonrpc", "2.0");
        node.set("id", id == null ? json.nullNode() : id);
        node.putObject("error").put("code", code).put("message", message);
        return node;
    }

    private static String version() {
        String v = McpProtocol.class.getPackage().getImplementationVersion();
        return v == null ? "dev" : v;
    }
}
