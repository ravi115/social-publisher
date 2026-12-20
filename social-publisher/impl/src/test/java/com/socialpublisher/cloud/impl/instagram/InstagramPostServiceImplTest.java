package com.socialpublisher.cloud.impl.instagram;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.socialpublisher.cloud.api.Account;
import com.socialpublisher.cloud.api.PlatformRegistration;
import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.TokenSet;
import com.socialpublisher.cloud.api.upload.UploadContext;
import com.socialpublisher.cloud.impl.client.InstagramClient;
import com.socialpublisher.cloud.impl.client.PlatformClientFactory;
import com.socialpublisher.cloud.impl.upload.UploadContexts;
import java.lang.reflect.Constructor;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class InstagramPostServiceImplTest {
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final UploadContexts contexts = mock(UploadContexts.class);
    private final PlatformClientFactory clients = mock(PlatformClientFactory.class);
    private final InstagramClient client = mock(InstagramClient.class);
    private final InstagramPostServiceImpl service = new InstagramPostServiceImpl(contexts, clients);

    private final UUID accountId = UUID.randomUUID();
    private final TokenSet tokens = new TokenSet("access-for-this-account", null, Instant.now(),
            Instant.now().plusSeconds(3600), List.of());
    private final PlatformRegistration registration = new PlatformRegistration(UUID.randomUUID(),
            PlatformType.INSTAGRAM, Map.of(), true, null, "https://x/callback/instagram", Instant.now(),
            Instant.now());

    InstagramPostServiceImplTest() {
        Account account = new Account(accountId, PlatformType.INSTAGRAM, "ig-user-77", "u", "N", null, List.of(),
                Instant.now(), null, false, Instant.now(), Instant.now());
        when(contexts.load(accountId)).thenReturn(new UploadContext(account, registration, tokens));
        when(clients.instagram(registration)).thenReturn(client);
    }

    @Test
    void listCallsInstagramForTheAccountsOwnUserIdWithItsToken() {
        JsonNode page = JSON.readTree("{\"data\":[]}");
        when(client.recentMedia("ig-user-77", 5, "cursor", tokens)).thenReturn(page);
        assertThat(service.list(accountId, 5, "cursor")).isSameAs(page);
        verify(client).recentMedia("ig-user-77", 5, "cursor", tokens);
        verifyNoMoreInteractions(client);
    }

    @Test
    void getCallsInstagramWithThePostIdAndTheAccountsToken() {
        JsonNode media = JSON.readTree("{\"id\":\"m1\"}");
        when(client.media("m1", tokens)).thenReturn(media);
        assertThat(service.get(accountId, "m1")).isSameAs(media);
        verify(client).media("m1", tokens);
        verifyNoMoreInteractions(client);
    }

    @Test
    void postServiceHasNoWayToCreateAnUploadRow() {
        for (Constructor<?> constructor : InstagramPostServiceImpl.class.getConstructors()) {
            assertThat(constructor.getParameterTypes()).containsExactly(UploadContexts.class,
                    PlatformClientFactory.class);
        }
    }
}
