package com.socialpublisher.cloud.impl.linkedin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.socialpublisher.cloud.api.Account;
import com.socialpublisher.cloud.api.InvalidRequestException;
import com.socialpublisher.cloud.api.PlatformRegistration;
import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.TokenSet;
import com.socialpublisher.cloud.api.upload.UploadContext;
import com.socialpublisher.cloud.impl.client.LinkedInClient;
import com.socialpublisher.cloud.impl.client.PlatformClientFactory;
import com.socialpublisher.cloud.impl.upload.UploadContexts;
import java.lang.reflect.Constructor;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class LinkedInPostServiceImplTest {
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final UploadContexts contexts = mock(UploadContexts.class);
    private final PlatformClientFactory clients = mock(PlatformClientFactory.class);
    private final LinkedInClient client = mock(LinkedInClient.class);
    private final LinkedInPostServiceImpl service = new LinkedInPostServiceImpl(contexts, clients);

    private final UUID accountId = UUID.randomUUID();
    private final TokenSet tokens = new TokenSet("access-for-this-account", null, Instant.now(),
            Instant.now().plusSeconds(3600), List.of());
    private final PlatformRegistration registration = new PlatformRegistration(UUID.randomUUID(),
            PlatformType.LINKEDIN, Map.of(), true, null, "https://x/callback/linkedin", Instant.now(),
            Instant.now());

    LinkedInPostServiceImplTest() {
        Account account = new Account(accountId, PlatformType.LINKEDIN, "ext", "u", "N", null, List.of(),
                Instant.now(), null, false, Instant.now(), Instant.now());
        when(contexts.load(accountId)).thenReturn(new UploadContext(account, registration, tokens));
        when(clients.linkedin(registration)).thenReturn(client);
    }

    @Test
    void getCallsLinkedInWithThePostUrnAndTheAccountsToken() {
        JsonNode post = JSON.readTree("{\"id\":\"urn:li:share:1\"}");
        when(client.post("urn:li:share:1", tokens)).thenReturn(post);
        assertThat(service.get(accountId, "urn:li:share:1")).isSameAs(post);
        verify(client).post("urn:li:share:1", tokens);
        verifyNoMoreInteractions(client);
    }

    @Test
    void changeSendsOnlyTheChangeableFieldsWithTheUrnFromThePathAndTheAccountsToken() {
        JsonNode body = JSON.readTree("{\"commentary\":\"new text\",\"visibility\":\"PUBLIC\",\"author\":\"x\"}");
        service.change(accountId, "urn:li:share:1", body);

        ArgumentCaptor<JsonNode> set = ArgumentCaptor.forClass(JsonNode.class);
        verify(client).changePost(eq("urn:li:share:1"), set.capture(), eq(tokens));
        assertThat(set.getValue().propertyNames()).containsExactly("commentary");
        assertThat(set.getValue().get("commentary").asString()).isEqualTo("new text");
        verifyNoMoreInteractions(client);
    }

    @Test
    void changeWithNoChangeableFieldIsRejectedWithoutCallingLinkedIn() {
        assertThatThrownBy(() -> service.change(accountId, "urn:li:share:1", JSON.readTree("{\"visibility\":\"PUBLIC\"}")))
                .isInstanceOf(InvalidRequestException.class).hasMessageContaining("commentary");
        verify(client, never()).changePost(any(), any(), any());
    }

    @Test
    void deleteCallsLinkedInWithThePostUrnAndTheAccountsToken() {
        service.delete(accountId, "urn:li:share:1");
        verify(client).deletePost("urn:li:share:1", tokens);
        verifyNoMoreInteractions(client);
    }

    @Test
    void postServiceHasNoWayToCreateAnUploadRow() {
        for (Constructor<?> constructor : LinkedInPostServiceImpl.class.getConstructors()) {
            assertThat(constructor.getParameterTypes()).containsExactly(UploadContexts.class,
                    PlatformClientFactory.class);
        }
    }
}
