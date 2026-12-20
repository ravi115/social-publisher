package com.socialpublisher.cloud.impl.youtube;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.socialpublisher.cloud.api.Account;
import com.socialpublisher.cloud.api.NotFoundException;
import com.socialpublisher.cloud.api.PlatformRegistration;
import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.TokenSet;
import com.socialpublisher.cloud.api.upload.UploadContext;
import com.socialpublisher.cloud.impl.client.PlatformClientFactory;
import com.socialpublisher.cloud.impl.client.YouTubeClient;
import com.socialpublisher.cloud.impl.upload.UploadContexts;
import java.lang.reflect.Constructor;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.MissingNode;

class YouTubePostServiceImplTest {
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final UploadContexts contexts = mock(UploadContexts.class);
    private final PlatformClientFactory clients = mock(PlatformClientFactory.class);
    private final YouTubeClient client = mock(YouTubeClient.class);
    private final YouTubePostServiceImpl service = new YouTubePostServiceImpl(contexts, clients);

    private final UUID accountId = UUID.randomUUID();
    private final TokenSet tokens = new TokenSet("access-for-this-account", "r", Instant.now(),
            Instant.now().plusSeconds(3600), List.of());
    private final PlatformRegistration registration = new PlatformRegistration(UUID.randomUUID(),
            PlatformType.YOUTUBE, Map.of(), true, null, "https://x/callback/youtube", Instant.now(), Instant.now());

    YouTubePostServiceImplTest() {
        Account account = new Account(accountId, PlatformType.YOUTUBE, "ext", "u", "N", null, List.of(),
                Instant.now(), null, true, Instant.now(), Instant.now());
        when(contexts.load(accountId)).thenReturn(new UploadContext(account, registration, tokens));
        when(clients.youtube(registration)).thenReturn(client);
    }

    @Test
    void listCallsYouTubeWithTheAccountsToken() {
        JsonNode page = JSON.readTree("{\"items\":[]}");
        when(client.uploads(10, "next", tokens)).thenReturn(page);
        assertThat(service.list(accountId, 10, "next")).isSameAs(page);
        verify(client).uploads(10, "next", tokens);
        verifyNoMoreInteractions(client);
    }

    @Test
    void getCallsYouTubeWithTheVideoIdAndTheAccountsToken() {
        JsonNode video = JSON.readTree("{\"id\":\"v1\"}");
        when(client.video("v1", tokens)).thenReturn(video);
        assertThat(service.get(accountId, "v1")).isSameAs(video);
        verify(client).video("v1", tokens);
        verifyNoMoreInteractions(client);
    }

    @Test
    void getOfAVideoYouTubeDoesNotHaveIsNotFound() {
        when(client.video("gone", tokens)).thenReturn(MissingNode.getInstance());
        assertThatThrownBy(() -> service.get(accountId, "gone")).isInstanceOf(NotFoundException.class);
    }

    @Test
    void changeCallsYouTubeWithTheIdFromThePathTheBodyAndTheAccountsToken() {
        JsonNode body = JSON.readTree("{\"snippet\":{\"title\":\"new\"}}");
        JsonNode updated = JSON.readTree("{\"id\":\"v1\"}");
        when(client.update("v1", body, tokens)).thenReturn(updated);
        assertThat(service.change(accountId, "v1", body)).isSameAs(updated);
        verify(client).update("v1", body, tokens);
        verifyNoMoreInteractions(client);
    }

    @Test
    void deleteCallsYouTubeWithTheVideoIdAndTheAccountsToken() {
        service.delete(accountId, "v1");
        verify(client).delete("v1", tokens);
        verifyNoMoreInteractions(client);
    }

    @Test
    void postServiceHasNoWayToCreateAnUploadRow() {
        for (Constructor<?> constructor : YouTubePostServiceImpl.class.getConstructors()) {
            assertThat(constructor.getParameterTypes()).containsExactly(UploadContexts.class,
                    PlatformClientFactory.class);
        }
    }
}
