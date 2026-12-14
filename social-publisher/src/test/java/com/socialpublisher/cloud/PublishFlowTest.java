package com.socialpublisher.cloud;

import com.socialpublisher.cloud.api.Account;
import com.socialpublisher.cloud.api.Platform;
import com.socialpublisher.cloud.api.Post;
import com.socialpublisher.cloud.api.PublishOperations;
import com.socialpublisher.cloud.impl.post.PostRepository;
import com.socialpublisher.cloud.impl.account.AccountService;
import com.socialpublisher.cloud.impl.post.PublishService;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.net.URI;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.LoggerFactory;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

/** Real database (H2 here), faked YouTube: connect, upload, and repeat with the same idempotency key. */
@ExtendWith(OutputCaptureExtension.class)
@SpringBootTest(properties = {"DB_URL=jdbc:h2:mem:flow;DB_CLOSE_DELAY=-1", "APP_API_KEY=test",
        "APP_ENCRYPTION_KEY=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "OAUTH_REDIRECT_BASE=https://publisher.test/social-publisher", "YOUTUBE_CLIENT_ID=id", "YOUTUBE_CLIENT_SECRET=secret"})
@Import(PublishFlowTest.FakeHttp.class)
class PublishFlowTest {
    @TestConfiguration
    static class FakeHttp {
        private final RestClient.Builder builder = RestClient.builder();
        private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

        @Bean
        MockRestServiceServer platformServer() {
            return server;
        }

        @Bean
        @Primary
        RestClient fakeRestClient() {
            return builder.build();
        }
    }

    @Autowired AccountService accounts;
    @Autowired PublishService publisher;
    @Autowired PostRepository posts;
    @Autowired JdbcClient jdbc;
    @Autowired MockRestServiceServer server;

    @Test
    void secretsAreMaskedInMessagesAndStackTraces(CapturedOutput output) {
        LoggerFactory.getLogger(PublishFlowTest.class).error("GET /x?access_token=SECRET1&code=SECRET2 Bearer SECRET3",
                new IllegalStateException("body {\"refresh_token\": \"SECRET4\"} X-Amz-Signature=SECRET5"));

        assertFalse(output.getAll().contains("SECRET"));
        assertTrue(output.getAll().contains("java.lang.IllegalStateException"));
        assertTrue(output.getAll().contains("at com.socialpublisher"));
    }

    @Test
    void connectsPublishesAndDoesNotPostTwice() throws Exception {
        server.expect(requestTo("https://oauth2.googleapis.com/token"))
                .andRespond(withSuccess("{\"access_token\":\"plain-token\",\"expires_in\":3600}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://www.googleapis.com/youtube/v3/channels?part=snippet&mine=true"))
                .andRespond(withSuccess("{\"items\":[{\"id\":\"chan\",\"snippet\":{\"title\":\"Me\"}}]}", MediaType.APPLICATION_JSON));
        var headers = new HttpHeaders();
        headers.setLocation(URI.create("https://upload.example/session"));
        server.expect(requestTo("https://www.googleapis.com/upload/youtube/v3/videos?uploadType=resumable&part=snippet,status"))
                .andRespond(withSuccess().headers(headers));
        server.expect(requestTo("https://upload.example/session"))
                .andRespond(withSuccess("{\"id\":\"vid1\"}", MediaType.APPLICATION_JSON));

        String login = accounts.startLogin(Platform.YOUTUBE);
        String state = UriComponentsBuilder.fromUriString(login).build().getQueryParams().getFirst("state");
        Account account = accounts.finishLogin(Platform.YOUTUBE, "code", state);
        assertEquals(0, jdbc.sql("select count(*) from account where access_token_enc like '%plain-token%'")
                .query(Integer.class).single());

        var request = new PublishOperations.Request(account.id(), "Title", "Text", null, false, null);
        var file = new PublishOperations.Upload("video/mp4", new ByteArrayResource("data".getBytes()));
        Post first = publisher.submit(request, file, "key-1");
        for (int i = 0; i < 100 && posts.get(first.id()).status() == Post.Status.PUBLISHING; i++) Thread.sleep(50);

        assertEquals(Post.Status.PUBLISHED, posts.get(first.id()).status());
        assertEquals("vid1", posts.get(first.id()).externalId());
        assertEquals(first.id(), publisher.submit(request, file, "key-1").id());
        server.verify();

        accounts.disconnect(account.id());
        assertEquals(0, accounts.list().size());
    }
}
