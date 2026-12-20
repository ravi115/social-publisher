package com.socialpublisher.cloud.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class ApiKeyAuthenticatorTest {
    private final ApiKeyAuthenticator authenticator = new ApiKeyAuthenticator("right-key");

    private boolean call(String header) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/platforms");
        if (header != null) {
            request.addHeader("X-API-Key", header);
        }
        return authenticator.authenticate(request);
    }

    @Test
    void rightKeyIsAccepted() {
        assertThat(call("right-key")).isTrue();
    }

    @Test
    void wrongKeyIsRejected() {
        assertThat(call("wrong-key")).isFalse();
    }

    @Test
    void keyThatOnlyStartsLikeTheRightOneIsRejected() {
        assertThat(call("right-key-and-more")).isFalse();
        assertThat(call("right")).isFalse();
    }

    @Test
    void missingKeyIsRejected() {
        assertThat(call(null)).isFalse();
    }

    @Test
    void emptyKeyIsRejected() {
        assertThat(call("")).isFalse();
    }

    @Test
    void applicationDoesNotStartWithABlankConfiguredKey() {
        assertThatThrownBy(() -> new ApiKeyAuthenticator("")).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_API_KEY");
        assertThatThrownBy(() -> new ApiKeyAuthenticator("   ")).isInstanceOf(IllegalStateException.class);
    }
}
