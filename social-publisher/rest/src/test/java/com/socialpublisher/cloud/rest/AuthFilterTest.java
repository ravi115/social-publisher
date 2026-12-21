package com.socialpublisher.cloud.rest;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.json.JsonMapper;

class AuthFilterTest {
    private final AuthFilter filter = new AuthFilter(new ApiKeyAuthenticator("key"), JsonMapper.builder().build());

    private MockHttpServletResponse call(String path, String key, MockFilterChain chain) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
        request.setServletPath(path);
        if (key != null) {
            request.addHeader("X-API-Key", key);
        }
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, chain);
        return response;
    }

    @Test
    void wrongOrMissingKeyNeverReachesTheChain() throws Exception {
        for (String key : new String[] {null, "", "wrong"}) {
            MockFilterChain chain = new MockFilterChain();
            MockHttpServletResponse response = call("/api/platforms", key, chain);
            assertThat(response.getStatus()).isEqualTo(401);
            assertThat(response.getContentType()).isEqualTo("application/problem+json");
            assertThat(chain.getRequest()).isNull();
        }
    }

    @Test
    void rightKeyAndOpenPathsPass() throws Exception {
        MockFilterChain authorized = new MockFilterChain();
        call("/api/platforms", "key", authorized);
        assertThat(authorized.getRequest()).isNotNull();
        MockFilterChain open = new MockFilterChain();
        call("/callback/youtube", null, open);
        assertThat(open.getRequest()).isNotNull();
    }

    @Test
    void theMcpEndpointNeedsTheKeyToo() throws Exception {
        for (String path : new String[] {"/mcp", "/mcp/instagram"}) {
            MockFilterChain denied = new MockFilterChain();
            assertThat(call(path, null, denied).getStatus()).isEqualTo(401);
            assertThat(denied.getRequest()).isNull();
            MockFilterChain allowed = new MockFilterChain();
            call(path, "key", allowed);
            assertThat(allowed.getRequest()).isNotNull();
        }
        MockFilterChain other = new MockFilterChain();
        call("/mcpx", null, other);
        assertThat(other.getRequest()).isNotNull();
    }
}
