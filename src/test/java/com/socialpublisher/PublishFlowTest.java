package com.socialpublisher;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.socialpublisher.account.Account;
import com.socialpublisher.account.AccountService;
import com.socialpublisher.platform.Platform;
import com.socialpublisher.post.Post;
import com.socialpublisher.post.PostRepository;
import com.socialpublisher.post.PublishService;
import java.net.URI;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Real database, faked YouTube: connect, upload, and repeat with the same idempotency key. */
@Testcontainers
@SpringBootTest(properties = {"DB_PASSWORD=unused", "APP_API_KEY=test",
        "APP_ENCRYPTION_KEY=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "YOUTUBE_CLIENT_ID=id", "YOUTUBE_CLIENT_SECRET=secret"})
@Import(PublishFlowTest.FakeHttp.class)
class PublishFlowTest {
    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    static final RestClient.Builder BUILDER = RestClient.builder();
    static final MockRestServiceServer SERVER = MockRestServiceServer.bindTo(BUILDER).build();

    @TestConfiguration
    static class FakeHttp {
        @Bean
        @Primary
        RestClient fakeRestClient() {
            return BUILDER.build();
        }
    }

    @Autowired AccountService accounts;
    @Autowired PublishService publisher;
    @Autowired PostRepository posts;
    @Autowired JdbcClient jdbc;

    @Test
    void connectsPublishesAndDoesNotPostTwice() throws Exception {
        SERVER.expect(requestTo("https://www.googleapis.com/youtube/v3/channels?part=snippet&mine=true"))
                .andRespond(withSuccess("{\"items\":[{\"id\":\"chan\",\"snippet\":{\"title\":\"Me\"}}]}", MediaType.APPLICATION_JSON));
        var headers = new HttpHeaders();
        headers.setLocation(URI.create("https://upload.example/session"));
        SERVER.expect(requestTo("https://www.googleapis.com/upload/youtube/v3/videos?uploadType=resumable&part=snippet,status"))
                .andRespond(withSuccess().headers(headers));
        SERVER.expect(requestTo("https://upload.example/session"))
                .andRespond(withSuccess("{\"id\":\"vid1\"}", MediaType.APPLICATION_JSON));

        Account account = accounts.connectWithToken(Platform.YOUTUBE, "plain-token");
        assertEquals(0, jdbc.sql("select count(*) from account where access_token_enc like '%plain-token%'")
                .query(Integer.class).single());

        var request = new PublishService.Request(account.id(), "Title", "Text", null, false, null, null);
        var file = new MockMultipartFile("file", "v.mp4", "video/mp4", "data".getBytes());
        Post first = publisher.submit(request, file, "key-1");
        for (int i = 0; i < 100 && posts.get(first.id()).status() == Post.Status.PUBLISHING; i++) Thread.sleep(50);

        assertEquals(Post.Status.PUBLISHED, posts.get(first.id()).status());
        assertEquals("vid1", posts.get(first.id()).externalId());
        assertEquals(first.id(), publisher.submit(request, file, "key-1").id());
        SERVER.verify();
    }
}
