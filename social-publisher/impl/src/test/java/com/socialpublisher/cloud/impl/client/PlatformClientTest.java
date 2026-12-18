package com.socialpublisher.cloud.impl.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.socialpublisher.cloud.api.PlatformCallException;
import com.socialpublisher.cloud.api.PlatformUrls;
import com.socialpublisher.cloud.api.TokenSet;
import java.net.URI;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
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
    void instagramExchangesForALongLivedToken() {
        server.expect(requestTo("https://token.test/v27.0/oauth/access_token")).andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("{\"access_token\":\"short\"}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://token.test/v27.0/oauth/access_token")).andExpect(method(HttpMethod.POST))
                .andExpect(request -> assertThat(request.getBody().toString())
                        .contains("grant_type=fb_exchange_token", "fb_exchange_token=short"))
                .andRespond(withSuccess("{\"access_token\":\"long\",\"expires_in\":5184000}", MediaType.APPLICATION_JSON));

        TokenSet tokens = new InstagramClient(config, urls, builder.build()).exchangeCode("c", "https://me.test/cb");
        assertThat(tokens.accessToken()).isEqualTo("long");
        assertThat(tokens.expiresAt()).isEqualTo(tokens.issuedAt().plusSeconds(5184000));
        server.verify();
    }

    @Test
    void instagramAccountsAcrossPagesSkippingPagesWithoutOne() {
        server.expect(request -> {
                    assertThat(request.getURI().getPath()).isEqualTo("/v27.0/debug_token");
                    assertThat(request.getURI().getRawQuery()).contains("input_token=t", "access_token=my%20id%7Cs");
                })
                .andRespond(withSuccess("{\"data\":{\"scopes\":[\"instagram_basic\",\"pages_show_list\"]}}", MediaType.APPLICATION_JSON));
        server.expect(request -> assertThat(request.getURI().getRawQuery()).doesNotContain("after="))
                .andExpect(request -> assertThat(request.getURI().getPath()).isEqualTo("/v27.0/me/accounts"))
                .andExpect(header("Authorization", "Bearer t"))
                .andRespond(withSuccess("{\"data\":[{\"id\":\"p1\",\"instagram_business_account\":{\"id\":\"i1\",\"username\":\"one\"}},"
                        + "{\"id\":\"p2\"}],\"paging\":{\"cursors\":{\"after\":\"c2\"},\"next\":\"https://x\"}}", MediaType.APPLICATION_JSON));
        server.expect(request -> assertThat(request.getURI().getRawQuery()).contains("after=c2"))
                .andRespond(withSuccess("{\"data\":[{\"id\":\"p3\",\"instagram_business_account\":{\"id\":\"i2\",\"name\":\"Two\"}}],"
                        + "\"paging\":{\"cursors\":{\"after\":\"c3\"}}}", MediaType.APPLICATION_JSON));

        var accounts = new InstagramClient(config, urls, builder.build())
                .accounts(new TokenSet("t", null, java.time.Instant.now(), null, java.util.List.of()));
        assertThat(accounts).extracting("externalId").containsExactly("i1", "i2");
        assertThat(accounts.get(1).displayName()).isEqualTo("Two");
        assertThat(accounts.get(0).scopes()).containsExactly("instagram_basic", "pages_show_list");
        server.verify();
    }

    @Test
    void jsonSentWithAnotherContentTypeIsStillRead() {
        server.expect(request -> {
                    assertThat(request.getURI().getPath()).isEqualTo("/v27.0/debug_token");
                    assertThat(request.getURI().getRawQuery()).contains("input_token=t", "access_token=my%20id%7Cs");
                })
                .andRespond(withSuccess("{\"data\":{\"scopes\":[\"instagram_basic\"]}}", MediaType.parseMediaType("text/javascript;charset=UTF-8")));
        server.expect(request -> assertThat(request.getURI().getPath()).isEqualTo("/v27.0/me/accounts"))
                .andRespond(withSuccess("{\"data\":[{\"instagram_business_account\":{\"id\":\"i1\"}}]}", MediaType.TEXT_PLAIN));

        assertThat(new InstagramClient(config, urls, builder.build())
                .accounts(new TokenSet("t", null, java.time.Instant.now(), null, java.util.List.of())))
                .extracting("externalId").containsExactly("i1");
    }

    @Test
    void platformErrorBecomesPlatformCallException() {
        server.expect(requestTo("https://token.test/token")).andRespond(withStatus(HttpStatus.BAD_REQUEST));
        assertThatThrownBy(() -> new YouTubeClient(config, urls, builder.build()).exchangeCode("c", "https://me.test/cb"))
                .isInstanceOf(PlatformCallException.class);
    }
}
