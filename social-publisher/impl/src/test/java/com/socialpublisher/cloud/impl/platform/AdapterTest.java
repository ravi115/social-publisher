package com.socialpublisher.cloud.impl.platform;

import com.socialpublisher.cloud.api.Profile;
import com.socialpublisher.cloud.api.PublishCommand;
import com.socialpublisher.cloud.api.TokenSet;
import com.socialpublisher.cloud.impl.config.AppProperties;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class AdapterTest {
    private final AppProperties.Client client = new AppProperties.Client("id", "secret", "202611");
    private final AppProperties properties = new AppProperties("k", "k", "http://localhost", "/tmp", client, client, client, null);

    @Test
    void youtubeAlwaysSendsPrivacyAndDefaultsToPrivate(@TempDir Path dir) throws Exception {
        var builder = RestClient.builder();
        var server = MockRestServiceServer.bindTo(builder).build();
        var headers = new HttpHeaders();
        headers.setLocation(URI.create("https://upload.example/session"));
        server.expect(requestTo("https://www.googleapis.com/upload/youtube/v3/videos?uploadType=resumable&part=snippet,status"))
                .andExpect(content().json("{\"status\":{\"privacyStatus\":\"private\"}}"))
                .andRespond(withSuccess().headers(headers));
        server.expect(requestTo("https://upload.example/session"))
                .andRespond(withSuccess("{\"id\":\"abc123\"}", MediaType.APPLICATION_JSON));
        Path video = Files.writeString(dir.resolve("v.mp4"), "data");

        String id = new YouTubeAdapter(builder.build(), properties).publish(new TokenSet("t", null, null),
                new Profile("c", "n"), new PublishCommand("Title", null, null, false, video, "video/mp4", null));

        assertEquals("abc123", id);
        server.verify();
    }

    @Test
    void aPastedInstagramTokenThatCannotBeRenewedYetStillGetsAnExpiry() {
        var builder = RestClient.builder();
        var server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(startsWith("https://graph.instagram.com/access_token"))).andRespond(withBadRequest());
        server.expect(requestTo(startsWith("https://graph.instagram.com/refresh_access_token"))).andRespond(withBadRequest());

        TokenSet tokens = new InstagramAdapter(builder.build(), properties).adopt("pasted");

        assertEquals("pasted", tokens.accessToken());
        assertNotNull(tokens.expiresAt());
        server.verify();
    }

    @Test
    void linkedinEscapesReservedCharactersButKeepsHashtags() {
        assertEquals("a \\(b\\) #tag", LinkedInAdapter.escape("a (b) #tag"));
    }

    @Test
    void instagramRejectsAPostWithoutMedia() {
        var adapter = new InstagramAdapter(RestClient.create(), properties);
        assertThrows(IllegalArgumentException.class,
                () -> adapter.validate(new PublishCommand(null, "text", null, false, null, null, null)));
    }
}
