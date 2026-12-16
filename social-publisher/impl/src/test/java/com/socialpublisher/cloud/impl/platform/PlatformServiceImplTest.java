package com.socialpublisher.cloud.impl.platform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.socialpublisher.cloud.api.ConflictException;
import com.socialpublisher.cloud.api.InvalidRequestException;
import com.socialpublisher.cloud.api.PlatformRegistration;
import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.impl.account.AccountRepository;
import com.socialpublisher.cloud.impl.signin.OAuthStateRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class PlatformServiceImplTest {
    private final PlatformRepository platforms = mock(PlatformRepository.class);
    private final AccountRepository accounts = mock(AccountRepository.class);
    private final PlatformServiceImpl service = new PlatformServiceImpl(platforms, accounts,
            mock(OAuthStateRepository.class),
            List.of(new YouTubeDefinition(), new LinkedInDefinition(), new InstagramDefinition()));
    private final Map<String, String> youtube = Map.of("client_id", "a", "client_secret", "b", "scope", "c");
    private final PlatformRegistration stored = new PlatformRegistration(UUID.randomUUID(), PlatformType.YOUTUBE,
            youtube, false, "down", "https://x/callback/youtube", Instant.now(), Instant.now());

    @Test
    void missingKeyIsRejected() {
        assertThatThrownBy(() -> service.register(PlatformType.LINKEDIN, youtube))
                .isInstanceOf(InvalidRequestException.class).hasMessageContaining("Linkedin-Version");
    }

    @Test
    void duplicateIsRejected() {
        when(platforms.findByPlatform(PlatformType.YOUTUBE)).thenReturn(Optional.of(stored));
        assertThatThrownBy(() -> service.register(PlatformType.YOUTUBE, youtube)).isInstanceOf(ConflictException.class);
    }

    @Test
    void secretIsNeverReturned() {
        when(platforms.findByPlatform(PlatformType.YOUTUBE)).thenReturn(Optional.of(stored));
        assertThat(service.get(PlatformType.YOUTUBE).appConfig()).containsKey("client_id").doesNotContainKey("client_secret");
    }

    @Test
    void enableClearsTheMessageAndDisableSetsADefault() {
        when(platforms.findByPlatform(PlatformType.YOUTUBE)).thenReturn(Optional.of(stored));
        when(platforms.save(any())).thenAnswer(call -> call.getArgument(0));
        assertThat(service.setStatus(PlatformType.YOUTUBE, true, "ignored").statusMessage()).isNull();
        assertThat(service.setStatus(PlatformType.YOUTUBE, false, null).statusMessage())
                .isEqualTo("YOUTUBE is currently unavailable. We are working on it.");
        ArgumentCaptor<PlatformRegistration> saved = ArgumentCaptor.forClass(PlatformRegistration.class);
        verify(platforms, org.mockito.Mockito.times(2)).save(saved.capture());
        assertThat(saved.getValue().appConfig()).containsKey("client_secret");
    }

    @Test
    void deleteIsRefusedWhileAccountsExist() {
        when(platforms.findByPlatform(PlatformType.YOUTUBE)).thenReturn(Optional.of(stored));
        when(accounts.existsByPlatformId(stored.id())).thenReturn(true);
        assertThatThrownBy(() -> service.delete(PlatformType.YOUTUBE)).isInstanceOf(ConflictException.class);
        verify(platforms, never()).deleteById(any());
    }
}
