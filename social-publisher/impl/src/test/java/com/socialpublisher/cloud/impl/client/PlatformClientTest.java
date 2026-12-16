package com.socialpublisher.cloud.impl.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.socialpublisher.cloud.api.PlatformCallException;
import com.socialpublisher.cloud.api.PlatformUrls;
import com.socialpublisher.cloud.api.TokenSet;
import java.net.URI;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class PlatformClientTest {
    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final PlatformUrls urls = new PlatformUrls(URI.create("https://auth.test"),
            URI.create("https://token.test"), URI.create("https://api.test"));
    private final Map<String, String> config = Map.of("client_id", "my id", "client_secret", "s",
            "scope", "openid profile w_member_social", "config_id", "77", "api_version", "v27.0");

    @Test
    void authorizationUrlIsEncoded() {
        String url = new LinkedInClient(config, urls, builder.build())
                .authorizationUrl("st", "https://me.test/social-publisher/callback/linkedin");
        assertThat(url).startsWith("https://auth.test/oauth/v2/authorization?")
                .contains("client_id=my%20id", "state=st", "scope=openid%20profile%20w_member_social")
                .doesNotContain("client_secret");
    }

    @Test
    void linkedInTokenAndAccount() {
        server.expect(requestTo("https://token.test/oauth/v2/accessToken")).andRespond(withSuccess(
                "{\"access_token\":\"t\",\"expires_in\":60,\"scope\":\"openid,profile,w_member_social\"}",
                MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://api.test/v2/userinfo")).andExpect(header("Authorization", "Bearer t"))
                .andRespond(withSuccess("{\"sub\":\"p1\",\"name\":\"Pat\"}", MediaType.APPLICATION_JSON));
        LinkedInClient client = new LinkedInClient(config, urls, builder.build());

        TokenSet tokens = client.exchangeCode("c", "https://me.test/cb");
        assertThat(tokens.expiresAt()).isEqualTo(tokens.issuedAt().plusSeconds(60));
        assertThat(client.accounts(tokens)).singleElement().satisfies(account -> {
            assertThat(account.externalId()).isEqualTo("p1");
            assertThat(account.scopes()).containsExactlyElementsOf(client.requiredPermissions());
        });
    }

    @Test
    void platformErrorBecomesPlatformCallException() {
        server.expect(requestTo("https://token.test/token")).andRespond(withStatus(HttpStatus.BAD_REQUEST));
        assertThatThrownBy(() -> new YouTubeClient(config, urls, builder.build()).exchangeCode("c", "https://me.test/cb"))
                .isInstanceOf(PlatformCallException.class);
    }
}
