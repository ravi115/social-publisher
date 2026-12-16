package com.socialpublisher.cloud.impl.signin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.socialpublisher.cloud.api.PlatformAccount;
import com.socialpublisher.cloud.api.PlatformClient;
import com.socialpublisher.cloud.api.PlatformRegistration;
import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.SignInResult;
import com.socialpublisher.cloud.api.TokenSet;
import com.socialpublisher.cloud.impl.account.AccountRepository;
import com.socialpublisher.cloud.impl.client.PlatformClientFactory;
import com.socialpublisher.cloud.impl.platform.PlatformEntity;
import com.socialpublisher.cloud.impl.platform.PlatformJpaRepository;
import com.socialpublisher.cloud.impl.platform.PlatformRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SignInServiceImplTest {
    private final PlatformRepository platforms = mock(PlatformRepository.class);
    private final OAuthStateRepository states = mock(OAuthStateRepository.class);
    private final AccountRepository accounts = mock(AccountRepository.class);
    private final PlatformClientFactory clients = mock(PlatformClientFactory.class);
    private final PlatformClient client = mock(PlatformClient.class);
    private final SignInServiceImpl service = new SignInServiceImpl(platforms, mock(PlatformJpaRepository.class),
            states, accounts, clients);

    private SignInResult complete(String error, String cookie, Instant expiresAt, boolean enabled, List<String> granted) {
        PlatformEntity entity = mock(PlatformEntity.class);
        when(entity.platformType()).thenReturn(PlatformType.LINKEDIN);
        when(states.findById("s")).thenReturn(Optional.of(new OAuthStateEntity("s", entity, expiresAt)));
        when(states.deleteByState("s")).thenReturn(1);
        PlatformRegistration registration = new PlatformRegistration(UUID.randomUUID(), PlatformType.LINKEDIN, Map.of(),
                enabled, null, "https://me.test/cb", Instant.now(), Instant.now());
        when(platforms.findByPlatform(PlatformType.LINKEDIN)).thenReturn(Optional.of(registration));
        when(clients.clientFor(registration)).thenReturn(client);
        TokenSet tokens = new TokenSet("t", null, Instant.now(), null, granted);
        when(client.exchangeCode(any(), any())).thenReturn(tokens);
        when(client.requiredPermissions()).thenReturn(List.of("w"));
        when(client.accounts(tokens)).thenReturn(List.of(new PlatformAccount("e", null, "n", null, granted)));
        return service.complete(PlatformType.LINKEDIN, "c", "s", error, cookie);
    }

    private final Instant later = Instant.now().plusSeconds(60);

    @Test
    void connects() {
        assertThat(complete(null, "s", later, true, List.of("w"))).isEqualTo(SignInResult.CONNECTED);
        verify(accounts).save(any(), any(), any());
    }

    @Test
    void refusesWithoutSavingAnything() {
        assertThat(complete(null, "other", later, true, List.of("w"))).isEqualTo(SignInResult.EXPIRED);
        assertThat(complete(null, "s", Instant.now().minusSeconds(1), true, List.of("w"))).isEqualTo(SignInResult.EXPIRED);
        assertThat(complete("access_denied", "s", later, true, List.of("w"))).isEqualTo(SignInResult.CANCELLED);
        assertThat(complete("server_error", "s", later, true, List.of("w"))).isEqualTo(SignInResult.PLATFORM);
        assertThat(complete(null, "s", later, false, List.of("w"))).isEqualTo(SignInResult.UNAVAILABLE);
        assertThat(complete(null, "s", later, true, List.of())).isEqualTo(SignInResult.PERMISSIONS);
        verify(accounts, never()).save(any(), any(), any());
    }
}
