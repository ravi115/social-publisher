package com.socialpublisher.cloud.impl.upload;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.socialpublisher.cloud.api.Account;
import com.socialpublisher.cloud.api.InvalidRequestException;
import com.socialpublisher.cloud.api.NotFoundException;
import com.socialpublisher.cloud.api.PlatformClient;
import com.socialpublisher.cloud.api.PlatformRegistration;
import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.TokenSet;
import com.socialpublisher.cloud.api.upload.UploadContext;
import com.socialpublisher.cloud.impl.account.AccountRepository;
import com.socialpublisher.cloud.impl.client.PlatformClientFactory;
import com.socialpublisher.cloud.impl.platform.PlatformRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class UploadContextsTest {
    private final AccountRepository accounts = mock(AccountRepository.class);
    private final PlatformRepository platforms = mock(PlatformRepository.class);
    private final PlatformClientFactory clients = mock(PlatformClientFactory.class);
    private final PlatformClient client = mock(PlatformClient.class);
    private final UploadContexts contexts = new UploadContexts(accounts, platforms, clients);

    private final UUID accountId = UUID.randomUUID();
    private final Account account = new Account(accountId, PlatformType.YOUTUBE, "ext", "u", "U", null, List.of(),
            Instant.now(), null, true, Instant.now(), Instant.now());
    private final PlatformRegistration registration = new PlatformRegistration(UUID.randomUUID(),
            PlatformType.YOUTUBE, Map.of(), true, null, "https://x/callback/youtube", Instant.now(), Instant.now());

    private void given(TokenSet tokens) {
        when(accounts.findById(accountId)).thenReturn(Optional.of(account));
        when(platforms.findByPlatform(PlatformType.YOUTUBE)).thenReturn(Optional.of(registration));
        when(accounts.tokens(accountId)).thenReturn(Optional.of(tokens));
        when(clients.clientFor(registration)).thenReturn(client);
    }

    private static TokenSet tokens(String access, String refresh, Instant expiresAt) {
        return new TokenSet(access, refresh, Instant.now().minusSeconds(3000), expiresAt, List.of());
    }

    @Test
    void tokenThatLastsBeyondTwoMinutesIsUsedAsIs() {
        TokenSet tokens = tokens("a", "r", Instant.now().plus(Duration.ofMinutes(3)));
        given(tokens);

        UploadContext context = contexts.load(accountId);

        assertThat(context.tokens()).isSameAs(tokens);
        assertThat(context.account()).isSameAs(account);
        assertThat(context.registration()).isSameAs(registration);
        verify(client, never()).refresh(any());
        verify(accounts, never()).updateTokens(any(), any());
    }

    @Test
    void tokenWithNoExpiryIsNeverRenewed() {
        TokenSet tokens = tokens("a", "r", null);
        given(tokens);

        assertThat(contexts.load(accountId).tokens()).isSameAs(tokens);
        verify(client, never()).refresh(any());
    }

    @Test
    void tokenExpiringWithinTwoMinutesIsRenewedAndSaved() {
        TokenSet old = tokens("old", "r", Instant.now().plusSeconds(90));
        TokenSet fresh = tokens("new", "r", Instant.now().plus(Duration.ofHours(1)));
        given(old);
        when(client.refresh(old)).thenReturn(fresh);

        UploadContext context = contexts.load(accountId);

        assertThat(context.tokens()).isSameAs(fresh);
        verify(accounts).updateTokens(accountId, fresh);
    }

    @Test
    void alreadyExpiredTokenWithRefreshTokenIsRenewedAndSaved() {
        TokenSet old = tokens("old", "r", Instant.now().minusSeconds(10));
        TokenSet fresh = tokens("new", "r", Instant.now().plus(Duration.ofHours(1)));
        given(old);
        when(client.refresh(old)).thenReturn(fresh);

        assertThat(contexts.load(accountId).tokens().accessToken()).isEqualTo("new");
        verify(accounts).updateTokens(accountId, fresh);
    }

    @Test
    void lapsingTokenWithoutRefreshTokenAsksToReconnect() {
        given(tokens("old", null, Instant.now().plusSeconds(30)));

        assertThatThrownBy(() -> contexts.load(accountId)).isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("Reconnect");
        verify(accounts, never()).updateTokens(any(), any());
    }

    @Test
    void unknownAccountIsNotFound() {
        when(accounts.findById(accountId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> contexts.load(accountId)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void unregisteredPlatformIsNotFound() {
        when(accounts.findById(accountId)).thenReturn(Optional.of(account));
        when(platforms.findByPlatform(PlatformType.YOUTUBE)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> contexts.load(accountId)).isInstanceOf(NotFoundException.class)
                .hasMessageContaining("Platform");
    }

    @Test
    void accountWithoutStoredTokensIsNotFound() {
        when(accounts.findById(accountId)).thenReturn(Optional.of(account));
        when(platforms.findByPlatform(PlatformType.YOUTUBE)).thenReturn(Optional.of(registration));
        when(accounts.tokens(accountId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> contexts.load(accountId)).isInstanceOf(NotFoundException.class);
    }
}
