package com.socialpublisher.cloud.mcp;

import static org.assertj.core.api.Assertions.assertThat;

import com.socialpublisher.cloud.api.PlatformType;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class ToolCatalogTest {
    private final McpTestSupport s = new McpTestSupport(PlatformType.values());

    @Test
    void thereAreTwentyFourToolsAndTheNamesFollowTheRule() {
        List<String> names = s.catalog.all().stream().map(McpTool::name).toList();
        assertThat(names).hasSize(24).doesNotHaveDuplicates();
        for (McpTool tool : s.catalog.all()) {
            String prefix = tool.platform() == null ? "" : tool.platform().name().toLowerCase() + "_";
            assertThat(tool.name()).startsWith(prefix).matches("[a-z_]+");
        }
        assertThat(s.catalog.all().stream().filter(t -> t.platform() == null).map(McpTool::name))
                .containsExactly("list_accounts", "get_upload", "list_uploads");
    }

    @Test
    void everyToolIsDescribedAndTheDescriptionIsTheOneInTheDocument() throws Exception {
        String doc = Files.readString(Path.of("../../docs/mcp.md"));
        for (McpTool tool : s.catalog.all()) {
            assertThat(tool.description()).as(tool.name()).isNotBlank();
            assertThat(doc).as("docs/mcp.md has the description of " + tool.name()).contains(tool.description());
            JsonNode props = tool.inputSchema().get("properties");
            props.propertyNames().forEach(field -> assertThat(props.get(field).get("description").asString())
                    .as(tool.name() + "." + field).isNotBlank());
        }
    }

    @Test
    void everyToolButTheListOfAccountsNeedsAnAccount() {
        for (McpTool tool : s.catalog.all()) {
            List<String> required = new java.util.ArrayList<>();
            JsonNode node = tool.inputSchema().get("required");
            if (node != null) {
                node.forEach(n -> required.add(n.asString()));
            }
            if (tool.name().equals("list_accounts")) {
                assertThat(required).isEmpty();
            } else {
                assertThat(required).as(tool.name()).contains("account_id");
            }
        }
    }

    @Test
    void everyPostAndChangeToolTakesExtra() {
        for (McpTool tool : s.catalog.all()) {
            boolean takes = tool.inputSchema().get("properties").has("extra");
            boolean should = tool.hint() == McpTool.Hint.WRITE || tool.hint() == McpTool.Hint.CHANGE;
            if (tool.name().equals("get_upload") || tool.name().equals("list_uploads")) {
                continue;
            }
            assertThat(takes).as(tool.name()).isEqualTo(should);
        }
    }

    @Test
    void theHintsTellWhatIsSafe() {
        JsonNode list = s.send(null, "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\"}").get("result").get("tools");
        for (JsonNode tool : list) {
            JsonNode hints = tool.get("annotations");
            String name = tool.get("name").asString();
            if (name.endsWith("_delete_video") || name.endsWith("_delete_post")) {
                assertThat(hints.get("destructiveHint").asBoolean()).as(name).isTrue();
                assertThat(hints.get("readOnlyHint").asBoolean()).as(name).isFalse();
            } else if (name.contains("_get_") || name.contains("_list_") || name.startsWith("list_") || name.startsWith("get_")) {
                assertThat(hints.get("readOnlyHint").asBoolean()).as(name).isTrue();
            } else if (name.contains("_update_")) {
                assertThat(hints.get("idempotentHint").asBoolean()).as(name).isTrue();
                assertThat(hints.get("destructiveHint").asBoolean()).as(name).isFalse();
            } else {
                assertThat(hints.get("readOnlyHint").asBoolean()).as(name).isFalse();
                assertThat(hints.get("destructiveHint").asBoolean()).as(name).isFalse();
                assertThat(hints.get("idempotentHint").asBoolean()).as(name).isFalse();
            }
        }
    }
}
