package com.socialpublisher.cloud.mcp;

import com.socialpublisher.cloud.api.InvalidRequestException;
import com.socialpublisher.cloud.api.PlatformType;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;

/** /mcp offers the tools of every registered platform; /mcp/{platform} only that platform's (and the common ones). */
@RestController
class McpController {
    private final JsonMapper json;
    private final McpProtocol protocol;

    McpController(JsonMapper json, McpProtocol protocol) {
        this.json = json;
        this.protocol = protocol;
    }

    @PostMapping({"/mcp", "/mcp/{platform}"})
    ResponseEntity<byte[]> post(@PathVariable(required = false) String platform, @RequestBody String body) {
        PlatformType only = null;
        if (platform != null) {
            only = platformOf(platform);
            if (only == null) {
                return problem(HttpStatus.NOT_FOUND, "No tools for '" + platform + "': it is not a registered platform");
            }
        }
        JsonNode message;
        try {
            message = json.readTree(body);
        } catch (JacksonException e) {
            return reply(HttpStatus.BAD_REQUEST, json.writeValueAsBytes(protocol.error(null, -32700, "Parse error")));
        }
        if (message == null || message.isMissingNode()) {
            return reply(HttpStatus.BAD_REQUEST, json.writeValueAsBytes(protocol.error(null, -32700, "Parse error")));
        }
        if (message.isArray()) {
            ArrayNode answers = json.createArrayNode();
            for (JsonNode one : message) {
                protocol.handle(one, only).ifPresent(answers::add);
            }
            return answers.isEmpty() ? ResponseEntity.accepted().build()
                    : reply(HttpStatus.OK, json.writeValueAsBytes(answers));
        }
        Optional<tools.jackson.databind.node.ObjectNode> answer = protocol.handle(message, only);
        return answer.isPresent() ? reply(HttpStatus.OK, json.writeValueAsBytes(answer.get()))
                : ResponseEntity.accepted().build();
    }

    /** There is no stream to open and no session to close. */
    @RequestMapping(path = {"/mcp", "/mcp/{platform}"},
            method = {RequestMethod.GET, RequestMethod.DELETE, RequestMethod.PUT, RequestMethod.PATCH})
    ResponseEntity<Void> notAllowed() {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).header(HttpHeaders.ALLOW, "POST").build();
    }

    private PlatformType platformOf(String name) {
        try {
            PlatformType type = PlatformType.from(name);
            return protocol.active().contains(type) ? type : null;
        } catch (InvalidRequestException e) {
            return null;
        }
    }

    private ResponseEntity<byte[]> problem(HttpStatus status, String detail) {
        var node = json.createObjectNode();
        node.put("title", status.getReasonPhrase());
        node.put("status", status.value());
        node.put("detail", detail);
        return ResponseEntity.status(status).contentType(MediaType.valueOf("application/problem+json"))
                .body(json.writeValueAsBytes(node));
    }

    private static ResponseEntity<byte[]> reply(HttpStatus status, byte[] body) {
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON).body(body);
    }
}
