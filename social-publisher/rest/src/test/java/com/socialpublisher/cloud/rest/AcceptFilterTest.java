package com.socialpublisher.cloud.rest;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class AcceptFilterTest {
    private String acceptSeenBy(String accept) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("DELETE", "/api/x");
        if (accept != null) {
            request.addHeader("Accept", accept);
        }
        MockFilterChain chain = new MockFilterChain();
        new AcceptFilter().doFilter(request, new MockHttpServletResponse(), chain);
        return ((HttpServletRequest) chain.getRequest()).getHeader("Accept");
    }

    @Test
    void jsonAlsoAcceptsOurErrors() throws Exception {
        assertThat(acceptSeenBy("application/json")).isEqualTo("application/json, application/problem+json");
    }

    @Test
    void otherAcceptValuesAreLeftAlone() throws Exception {
        assertThat(acceptSeenBy(null)).isNull();
        assertThat(acceptSeenBy("*/*")).isEqualTo("*/*");
        assertThat(acceptSeenBy("application/json, application/problem+json"))
                .isEqualTo("application/json, application/problem+json");
    }
}
