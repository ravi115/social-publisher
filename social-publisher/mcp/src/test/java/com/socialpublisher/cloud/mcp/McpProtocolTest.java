package com.socialpublisher.cloud.mcp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.socialpublisher.cloud.api.ConflictException;
import com.socialpublisher.cloud.api.InvalidRequestException;
import com.socialpublisher.cloud.api.NotFoundException;
import com.socialpublisher.cloud.api.PlatformCallException;
import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.PostType;
import com.socialpublisher.cloud.api.upload.Upload;
import com.socialpublisher.cloud.api.upload.UploadStatus;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

class McpProtocolTest {
    private static final String ACCOUNT = "11111111-1111-1111-1111-111111111111";

    private Upload accepted(PlatformType platform, PostType type) {
        return new Upload(UUID.fromString(ACCOUNT), UUID.fromString("22222222-2222-2222-2222-222222222222"), platform,
                type, null, UploadStatus.ACCEPTED, null, 0, Instant.now(), null, Instant.now(), Instant.now());
    }

    // ---- the protocol

    @Test
    void initializeAnswersWithTheVersionTheClientAsksForWhenWeKnowIt() {
        McpTestSupport s = new McpTestSupport(PlatformType.values());
        JsonNode known = s.send(null, "{\"jsonrpc\":\"2.0\",\"id\":7,\"method\":\"initialize\",\"params\":{\"protocolVersion\":\"2025-03-26\"}}");
        assertThat(known.get("id").asInt()).isEqualTo(7);
        assertThat(known.get("result").get("protocolVersion").asString()).isEqualTo("2025-03-26");
        assertThat(known.get("result").get("capabilities").get("tools").get("listChanged").asBoolean()).isFalse();
        assertThat(known.get("result").get("serverInfo").get("name").asString()).isEqualTo("social-publisher");
        JsonNode unknown = s.send(null, "{\"jsonrpc\":\"2.0\",\"id\":8,\"method\":\"initialize\",\"params\":{\"protocolVersion\":\"1999-01-01\"}}");
        assertThat(unknown.get("result").get("protocolVersion").asString()).isEqualTo("2025-06-18");
    }

    @Test
    void aNotificationAndAResponseGetNoAnswer() {
        McpTestSupport s = new McpTestSupport(PlatformType.values());
        assertThat(s.send(null, "{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}")).isNull();
        assertThat(s.send(null, "{\"jsonrpc\":\"2.0\",\"id\":3,\"result\":{}}")).isNull();
    }

    @Test
    void pingAnswersEmptyAndAnUnknownMethodIsMinus32601() {
        McpTestSupport s = new McpTestSupport(PlatformType.values());
        assertThat(s.send(null, "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"ping\"}").get("result").size()).isZero();
        assertThat(s.send(null, "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"resources/list\"}").get("error").get("code").asInt())
                .isEqualTo(-32601);
    }

    @Test
    void aMessageThatIsNotAnObjectIsAnInvalidRequest() {
        McpTestSupport s = new McpTestSupport(PlatformType.values());
        assertThat(s.send(null, "42").get("error").get("code").asInt()).isEqualTo(-32600);
    }

    // ---- which tools are offered

    @Test
    void allRegisteredPlatformsShowTheirToolsOnTheMainEndpoint() {
        assertThat(new McpTestSupport(PlatformType.values()).names(null)).hasSize(24);
    }

    @Test
    void aPlatformThatIsNotRegisteredHasNoTools() {
        McpTestSupport s = new McpTestSupport(PlatformType.YOUTUBE);
        assertThat(s.names(null)).hasSize(3 + 5).noneMatch(n -> n.startsWith("instagram_") || n.startsWith("linkedin_"));
        assertThat(new McpTestSupport().names(null)).containsExactly("list_accounts", "get_upload", "list_uploads");
    }

    @Test
    void thePlatformEndpointShowsTheCommonToolsAndThatPlatformOnly() {
        McpTestSupport s = new McpTestSupport(PlatformType.values());
        assertThat(s.names(PlatformType.INSTAGRAM)).hasSize(3 + 6).filteredOn(n -> !n.startsWith("instagram_"))
                .containsExactly("list_accounts", "get_upload", "list_uploads");
        assertThat(s.names(PlatformType.YOUTUBE)).hasSize(3 + 5);
        assertThat(s.names(PlatformType.LINKEDIN)).hasSize(3 + 10);
    }

    @Test
    void aToolOfAPlatformThatIsNotOfferedCannotBeCalled() {
        McpTestSupport s = new McpTestSupport(PlatformType.YOUTUBE);
        JsonNode answer = s.call("instagram_post_reel", "{\"account_id\":\"" + ACCOUNT + "\",\"video_url\":\"https://x/v.mp4\"}");
        assertThat(answer.get("error").get("code").asInt()).isEqualTo(-32602);
        assertThat(answer.get("error").get("message").asString()).contains("Unknown tool");
    }

    // ---- what a call does

    @Test
    void aPostToolAnswersWithTheUploadIdAndSendsThePlatformsOwnFieldsFlat() {
        McpTestSupport s = new McpTestSupport(PlatformType.values());
        ArgumentCaptor<JsonNode> body = ArgumentCaptor.forClass(JsonNode.class);
        when(s.uploads.accept(any(), any(), any(), body.capture())).thenReturn(accepted(PlatformType.INSTAGRAM, PostType.REEL));
        ObjectNode answer = s.call("instagram_post_reel",
                "{\"account_id\":\"" + ACCOUNT + "\",\"video_url\":\"https://x/v.mp4\",\"caption\":\"Hi\",\"share_to_feed\":true}");
        assertThat(answer.get("result").get("isError").asBoolean()).isFalse();
        assertThat(s.body(answer).get("upload_id").asString()).isEqualTo("22222222-2222-2222-2222-222222222222");
        assertThat(s.body(answer).get("status").asString()).isEqualTo("ACCEPTED");
        assertThat(body.getValue().propertyNames()).containsExactlyInAnyOrder("video_url", "caption", "share_to_feed");
        verify(s.uploads).accept(eq(UUID.fromString(ACCOUNT)), eq(PlatformType.INSTAGRAM), eq(PostType.REEL), any());
    }

    @Test
    void extraAddsFieldsButCannotReplaceOne() {
        McpTestSupport s = new McpTestSupport(PlatformType.values());
        ArgumentCaptor<JsonNode> body = ArgumentCaptor.forClass(JsonNode.class);
        when(s.uploads.accept(any(), any(), any(), body.capture())).thenReturn(accepted(PlatformType.LINKEDIN, PostType.TEXT));
        s.call("linkedin_post_text", "{\"account_id\":\"" + ACCOUNT + "\",\"commentary\":\"mine\","
                + "\"extra\":{\"commentary\":\"theirs\",\"contentLandingPage\":\"https://x\"}}");
        assertThat(body.getValue().get("commentary").asString()).isEqualTo("mine");
        assertThat(body.getValue().get("contentLandingPage").asString()).isEqualTo("https://x");
        assertThat(body.getValue().has("extra")).isFalse();
    }

    @Test
    void youTubeNotifiesSubscribersUnlessToldNotTo() {
        McpTestSupport s = new McpTestSupport(PlatformType.values());
        ArgumentCaptor<JsonNode> body = ArgumentCaptor.forClass(JsonNode.class);
        when(s.uploads.accept(any(), any(), any(), body.capture())).thenReturn(accepted(PlatformType.YOUTUBE, PostType.VIDEO));
        s.call("youtube_upload_video", "{\"account_id\":\"" + ACCOUNT + "\",\"video_url\":\"https://x/v.mp4\"}");
        assertThat(body.getValue().get("notifySubscribers").asBoolean()).isTrue();
        s.call("youtube_upload_video", "{\"account_id\":\"" + ACCOUNT + "\",\"video_url\":\"https://x/v.mp4\",\"notifySubscribers\":false}");
        assertThat(body.getValue().get("notifySubscribers").asBoolean()).isFalse();
    }

    @Test
    void updateSendsTheBodyWithoutTheIdsAndDeleteAnswersDone() {
        McpTestSupport s = new McpTestSupport(PlatformType.values());
        ArgumentCaptor<JsonNode> body = ArgumentCaptor.forClass(JsonNode.class);
        when(s.youtube.change(any(), eq("vid1"), body.capture())).thenReturn(s.json.readTree("{\"id\":\"vid1\"}"));
        ObjectNode changed = s.call("youtube_update_video", "{\"account_id\":\"" + ACCOUNT + "\",\"video_id\":\"vid1\","
                + "\"snippet\":{\"title\":\"T\",\"categoryId\":\"22\"}}");
        assertThat(s.body(changed).get("id").asString()).isEqualTo("vid1");
        assertThat(body.getValue().propertyNames()).containsExactly("snippet");
        ObjectNode deleted = s.call("youtube_delete_video", "{\"account_id\":\"" + ACCOUNT + "\",\"video_id\":\"vid1\"}");
        assertThat(s.body(deleted).get("deleted").asBoolean()).isTrue();
        verify(s.youtube).delete(UUID.fromString(ACCOUNT), "vid1");
        ObjectNode removed = s.call("linkedin_delete_post", "{\"account_id\":\"" + ACCOUNT + "\",\"post_id\":\"urn:li:share:1\"}");
        assertThat(s.body(removed).get("deleted").asBoolean()).isTrue();
        verify(s.linkedin).delete(UUID.fromString(ACCOUNT), "urn:li:share:1");
    }

    @Test
    void listCallsPassTheirPagingAndKeepTheLimits() {
        McpTestSupport s = new McpTestSupport(PlatformType.values());
        when(s.instagram.list(any(), eq(10), eq("abc"))).thenReturn(s.json.readTree("{\"data\":[]}"));
        assertThat(s.call("instagram_list_posts", "{\"account_id\":\"" + ACCOUNT + "\",\"limit\":10,\"after\":\"abc\"}")
                .get("result").get("isError").asBoolean()).isFalse();
        ObjectNode tooMany = s.call("instagram_list_posts", "{\"account_id\":\"" + ACCOUNT + "\",\"limit\":101}");
        assertThat(tooMany.get("result").get("isError").asBoolean()).isTrue();
        assertThat(s.body(tooMany).get("status").asInt()).isEqualTo(400);
        assertThat(s.body(tooMany).get("detail").asString()).contains("limit");
    }

    // ---- errors are the REST error body

    @Test
    void aMissingOrBadArgumentIsA400LikeTheRestCall() {
        McpTestSupport s = new McpTestSupport(PlatformType.values());
        ObjectNode none = s.call("get_upload", "{}");
        assertThat(none.get("result").get("isError").asBoolean()).isTrue();
        assertThat(s.body(none).get("status").asInt()).isEqualTo(400);
        assertThat(s.body(none).get("detail").asString()).isEqualTo("'account_id' is required");
        ObjectNode bad = s.call("get_upload", "{\"account_id\":\"nope\",\"upload_id\":\"x\"}");
        assertThat(s.body(bad).get("detail").asString()).isEqualTo("'account_id' is not a valid id");
        ObjectNode status = s.call("list_uploads", "{\"account_id\":\"" + ACCOUNT + "\",\"status\":\"DONE\"}");
        assertThat(s.body(status).get("detail").asString()).startsWith("'status' must be one of ACCEPTED");
    }

    @Test
    void theServiceErrorsKeepTheirStatus() {
        McpTestSupport s = new McpTestSupport(PlatformType.values());
        org.mockito.Mockito.doThrow(new NotFoundException("Account not found")).when(s.uploads).accept(any(), any(), any(), any());
        ObjectNode notFound = s.call("linkedin_post_text", "{\"account_id\":\"" + ACCOUNT + "\",\"commentary\":\"x\"}");
        assertThat(notFound.get("result").get("isError").asBoolean()).isTrue();
        assertThat(s.body(notFound).get("status").asInt()).isEqualTo(404);
        assertThat(s.body(notFound).get("detail").asString()).isEqualTo("Account not found");
        org.mockito.Mockito.doThrow(new ConflictException("Reconnect the account")).when(s.uploads).accept(any(), any(), any(), any());
        assertThat(s.body(s.call("linkedin_post_text", "{\"account_id\":\"" + ACCOUNT + "\",\"commentary\":\"x\"}"))
                .get("status").asInt()).isEqualTo(409);
        org.mockito.Mockito.doThrow(new InvalidRequestException("'video_url' is required")).when(s.uploads).accept(any(), any(), any(), any());
        assertThat(s.body(s.call("youtube_upload_video", "{\"account_id\":\"" + ACCOUNT + "\"}")).get("detail").asString())
                .isEqualTo("'video_url' is required");
    }

    @Test
    void aPlatformRefusalKeepsItsOwnStatusAndMessage() {
        McpTestSupport s = new McpTestSupport(PlatformType.values());
        JsonNode platformBody = s.json.readTree("{\"error\":{\"message\":\"Invalid media id\",\"code\":100}}");
        org.mockito.Mockito.doThrow(new PlatformCallException("refused", null, 400, platformBody, "Invalid media id", false))
                .when(s.instagram).get(any(), eq("nope"));
        ObjectNode refused = s.call("instagram_get_post", "{\"account_id\":\"" + ACCOUNT + "\",\"post_id\":\"nope\"}");
        assertThat(refused.get("result").get("isError").asBoolean()).isTrue();
        JsonNode body = s.body(refused);
        assertThat(body.get("status").asInt()).isEqualTo(400);
        assertThat(body.get("detail").asString()).isEqualTo("Invalid media id");
        assertThat(body.get("source").asString()).isEqualTo("PLATFORM");
        assertThat(body.get("platform_status").asInt()).isEqualTo(400);
        assertThat(body.get("platform_error").get("code").asInt()).isEqualTo(100);
        org.mockito.Mockito.doThrow(new PlatformCallException("busy", null, 503, null, "Busy", false)).when(s.instagram).get(any(), eq("down"));
        assertThat(s.body(s.call("instagram_get_post", "{\"account_id\":\"" + ACCOUNT + "\",\"post_id\":\"down\"}"))
                .get("status").asInt()).isEqualTo(502);
    }

    @Test
    void anUnexpectedFailureNeverShowsItsDetail() {
        McpTestSupport s = new McpTestSupport(PlatformType.values());
        when(s.accounts.list(any())).thenThrow(new IllegalStateException("jdbc:secret@host"));
        JsonNode body = s.body(s.call("list_accounts", "{}"));
        assertThat(body.get("status").asInt()).isEqualTo(500);
        assertThat(body.get("detail").asString()).startsWith("Something went wrong").doesNotContain("secret");
    }
}
