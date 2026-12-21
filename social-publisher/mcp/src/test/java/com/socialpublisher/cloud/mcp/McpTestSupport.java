package com.socialpublisher.cloud.mcp;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.socialpublisher.cloud.api.AccountService;
import com.socialpublisher.cloud.api.PlatformDescriptor;
import com.socialpublisher.cloud.api.PlatformService;
import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.instagram.InstagramPostService;
import com.socialpublisher.cloud.api.linkedin.LinkedInPostService;
import com.socialpublisher.cloud.api.upload.UploadService;
import com.socialpublisher.cloud.api.youtube.YouTubePostService;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** The protocol on mocked services, with the platforms that are "registered" chosen by the test. */
final class McpTestSupport {
    final JsonMapper json = JsonMapper.builder().build();
    final AccountService accounts = mock(AccountService.class);
    final UploadService uploads = mock(UploadService.class);
    final InstagramPostService instagram = mock(InstagramPostService.class);
    final YouTubePostService youtube = mock(YouTubePostService.class);
    final LinkedInPostService linkedin = mock(LinkedInPostService.class);
    final PlatformService platforms = mock(PlatformService.class);
    final McpProtocol protocol;
    final ToolCatalog catalog;

    McpTestSupport(PlatformType... registered) {
        List<PlatformDescriptor> descriptors = new ArrayList<>();
        for (PlatformType type : PlatformType.values()) {
            boolean on = List.of(registered).contains(type);
            descriptors.add(new PlatformDescriptor(type, on, on ? Boolean.TRUE : null, null, List.of(), List.of(), List.of()));
        }
        when(platforms.listSupported()).thenReturn(descriptors);
        catalog = new ToolCatalog(json, accounts, uploads, instagram, youtube, linkedin);
        protocol = new McpProtocol(json, catalog, platforms);
    }

    JsonNode send(PlatformType only, String message) {
        return protocol.handle(json.readTree(message), only).orElse(null);
    }

    ObjectNode call(String tool, String arguments) {
        JsonNode answer = send(null, "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/call\",\"params\":{\"name\":\"" + tool
                + "\",\"arguments\":" + arguments + "}}");
        return (ObjectNode) answer;
    }

    /** The text of the first content block, read as JSON. */
    JsonNode body(ObjectNode answer) {
        return json.readTree(answer.get("result").get("content").get(0).get("text").asString());
    }

    List<String> names(PlatformType only) {
        JsonNode answer = send(only, "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\"}");
        List<String> names = new ArrayList<>();
        answer.get("result").get("tools").forEach(t -> names.add(t.get("name").asString()));
        return names;
    }
}
