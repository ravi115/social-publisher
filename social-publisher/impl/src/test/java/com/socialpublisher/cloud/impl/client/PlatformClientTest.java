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
    void instagramListsTheAssignedAccountsAndReadsJsonSentAsTextJavascript() {
        server.expect(request -> {
                    assertThat(request.getURI().getPath()).isEqualTo("/v27.0/debug_token");
                    assertThat(request.getURI().getRawQuery()).contains("input_token=t", "access_token=my%20id%7Cs");
                })
                .andRespond(withSuccess("{\"data\":{\"scopes\":[\"instagram_basic\",\"instagram_content_publish\"]}}",
                        MediaType.parseMediaType("text/javascript;charset=UTF-8")));
        server.expect(request -> assertThat(request.getURI().getPath()).isEqualTo("/v27.0/me/assigned_instagram_accounts"))
                .andExpect(header("Authorization", "Bearer t"))
                .andRespond(withSuccess("{\"data\":[{\"id\":\"i1\",\"username\":\"one\"},{\"id\":\"i2\",\"name\":\"Two\"}]}",
                        MediaType.TEXT_PLAIN));

        var accounts = new InstagramClient(config, urls, builder.build())
                .accounts(new TokenSet("t", null, java.time.Instant.now(), null, java.util.List.of()));
        assertThat(accounts).extracting("externalId").containsExactly("i1", "i2");
        assertThat(accounts.get(1).displayName()).isEqualTo("Two");
        assertThat(accounts.get(0).scopes()).containsExactly("instagram_basic", "instagram_content_publish");
        server.verify();
    }

    @Test
    void youTubeAsksHowManyBytesWithTheApiTimeoutAndSendsBytesWithTheFileTimeout() {
        // received() carries no bytes, so it waits for an answer as long as an API call (60 s), not a file piece (20 min)
        RestClient.Builder transferBuilder = RestClient.builder();
        MockRestServiceServer transferServer = MockRestServiceServer.bindTo(transferBuilder).build();
        server.expect(requestTo("https://upload.test/u?upload_id=1")).andExpect(method(HttpMethod.PUT))
                .andExpect(header("Content-Range", "bytes */10"))
                .andRespond(withStatus(HttpStatus.PERMANENT_REDIRECT).header("Range", "bytes=0-3"));
        transferServer.expect(requestTo("https://upload.test/u?upload_id=1")).andExpect(method(HttpMethod.PUT))
                .andExpect(header("Content-Range", "bytes 4-9/10"))
                .andRespond(withStatus(HttpStatus.CREATED).body("{\"id\":\"v1\"}").contentType(MediaType.APPLICATION_JSON));
        YouTubeClient client = new YouTubeClient(config, urls, builder.build(), transferBuilder.build());
        TokenSet tokens = new TokenSet("t", null, java.time.Instant.now(), null, java.util.List.of());

        assertThat(client.received("https://upload.test/u?upload_id=1", 10, tokens).nextByte()).isEqualTo(4);
        assertThat(client.send("https://upload.test/u?upload_id=1", new java.io.ByteArrayInputStream(new byte[6]), 4, 9, 10,
                tokens).videoId()).isEqualTo("v1");
        server.verify();
        transferServer.verify();
    }

    @Test
    void platformErrorBecomesPlatformCallException() {
        server.expect(requestTo("https://token.test/token")).andRespond(withStatus(HttpStatus.BAD_REQUEST));
        assertThatThrownBy(() -> new YouTubeClient(config, urls, builder.build()).exchangeCode("c", "https://me.test/cb"))
                .isInstanceOf(PlatformCallException.class);
    }
}
