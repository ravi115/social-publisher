package com.socialpublisher.cloud.mcp;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.socialpublisher.cloud.api.PlatformType;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class McpControllerTest {
    private static final String LIST = "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\"}";

    private MockMvc mvc(PlatformType... registered) {
        McpTestSupport s = new McpTestSupport(registered);
        return MockMvcBuilders.standaloneSetup(new McpController(s.json, s.protocol)).build();
    }

    @Test
    void aPostGetsAJsonAnswerEvenWhenTheClientAlsoAcceptsAnEventStream() throws Exception {
        mvc(PlatformType.values()).perform(post("/mcp").contentType(MediaType.APPLICATION_JSON)
                        .accept("application/json, text/event-stream").content(LIST))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.result.tools.length()").value(24));
    }

    @Test
    void aClientThatAcceptsOnlyAnEventStreamIsStillAnswered() throws Exception {
        mvc(PlatformType.values()).perform(post("/mcp").contentType(MediaType.APPLICATION_JSON)
                        .accept("text/event-stream").content(LIST))
                .andExpect(status().isOk()).andExpect(jsonPath("$.result.tools.length()").value(24));
    }

    @Test
    void aNotificationIsAcceptedWithNoBody() throws Exception {
        mvc(PlatformType.values()).perform(post("/mcp").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}"))
                .andExpect(status().isAccepted()).andExpect(content().string(""));
    }

    @Test
    void brokenJsonIsAParseError() throws Exception {
        mvc(PlatformType.values()).perform(post("/mcp").contentType(MediaType.APPLICATION_JSON).content("{nope"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value(-32700));
    }

    @Test
    void aBatchIsAnsweredMessageByMessage() throws Exception {
        mvc(PlatformType.values()).perform(post("/mcp").contentType(MediaType.APPLICATION_JSON).content(
                        "[{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"ping\"},{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}]"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void thereIsNoStreamAndNoSession() throws Exception {
        MockMvc mvc = mvc(PlatformType.values());
        mvc.perform(get("/mcp")).andExpect(status().isMethodNotAllowed()).andExpect(header().string("Allow", "POST"));
        mvc.perform(delete("/mcp")).andExpect(status().isMethodNotAllowed());
    }

    @Test
    void thePlatformPathAnswersForARegisteredPlatformInAnyCase() throws Exception {
        MockMvc mvc = mvc(PlatformType.values());
        mvc.perform(post("/mcp/Instagram").contentType(MediaType.APPLICATION_JSON).content(LIST))
                .andExpect(status().isOk()).andExpect(jsonPath("$.result.tools.length()").value(9));
    }

    @Test
    void anUnknownOrUnregisteredPlatformPathIs404() throws Exception {
        mvc(PlatformType.YOUTUBE).perform(post("/mcp/tiktok").contentType(MediaType.APPLICATION_JSON).content(LIST))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.status").value(404));
        mvc(PlatformType.YOUTUBE).perform(post("/mcp/instagram").contentType(MediaType.APPLICATION_JSON).content(LIST))
                .andExpect(status().isNotFound());
    }
}
