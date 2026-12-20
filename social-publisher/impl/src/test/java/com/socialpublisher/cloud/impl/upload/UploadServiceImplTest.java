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
import com.socialpublisher.cloud.api.PlatformRegistration;
import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.PlatformUnavailableException;
import com.socialpublisher.cloud.api.PostType;
import com.socialpublisher.cloud.api.upload.PlatformUploader;
import com.socialpublisher.cloud.api.upload.RequestValidator;
import com.socialpublisher.cloud.api.upload.Upload;
import com.socialpublisher.cloud.api.upload.UploadResult;
import com.socialpublisher.cloud.api.upload.UploadStatus;
import com.socialpublisher.cloud.api.upload.UploadView;
import com.socialpublisher.cloud.impl.account.AccountRepository;
import com.socialpublisher.cloud.impl.platform.PlatformRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class UploadServiceImplTest {
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final AccountRepository accounts = mock(AccountRepository.class);
    private final PlatformRepository platforms = mock(PlatformRepository.class);
    private final UploadRepository uploads = mock(UploadRepository.class);
    private final RequestValidator validator = mock(RequestValidator.class);
    private final PlatformUploader uploader = mock(PlatformUploader.class);
    private UploadServiceImpl service;

    private final UUID accountId = UUID.randomUUID();
    private final JsonNode request = JSON.readTree("{\"video_url\":\"https://x.test/v.mp4\"}");

    @BeforeEach
    void wire() {
        when(validator.platform()).thenReturn(PlatformType.YOUTUBE);
        when(uploader.platform()).thenReturn(PlatformType.YOUTUBE);
        service = new UploadServiceImpl(accounts, platforms, uploads, List.of(validator), List.of(uploader));
    }

    private Account account(PlatformType platform, Instant expiresAt, boolean renewable) {
        return new Account(accountId, platform, "ext", "user", "Name", null, List.of(), Instant.now(), expiresAt,
                renewable, Instant.now(), Instant.now());
    }

    private PlatformRegistration registration(boolean enabled) {
        return new PlatformRegistration(UUID.randomUUID(), PlatformType.YOUTUBE, Map.of(), enabled, null,
                "https://x/callback/youtube", Instant.now(), Instant.now());
    }

    private void connectedYouTubeAccount(boolean platformEnabled) {
        when(accounts.findById(accountId)).thenReturn(Optional.of(account(PlatformType.YOUTUBE, null, true)));
        when(platforms.findByPlatform(PlatformType.YOUTUBE)).thenReturn(Optional.of(registration(platformEnabled)));
    }

    @Test
    void unknownAccountIsNotFoundAndNothingIsSaved() {
        when(accounts.findById(accountId)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.accept(accountId, PlatformType.YOUTUBE, PostType.VIDEO, request))
                .isInstanceOf(NotFoundException.class);
        verify(uploads, never()).save(any());
    }

    @Test
    void accountOfAnotherPlatformIsABadRequestAndNothingIsSaved() {
        when(accounts.findById(accountId)).thenReturn(Optional.of(account(PlatformType.LINKEDIN, null, true)));
        assertThatThrownBy(() -> service.accept(accountId, PlatformType.YOUTUBE, PostType.VIDEO, request))
                .isInstanceOf(InvalidRequestException.class);
        verify(uploads, never()).save(any());
        verify(validator, never()).validate(any(), any());
        verify(uploader, never()).step(any(), any());
    }

    @Test
    void accountThatIsNotConnectedIsAConflictAndNothingIsSaved() {
        when(accounts.findById(accountId)).thenReturn(
                Optional.of(account(PlatformType.YOUTUBE, Instant.now().minusSeconds(60), false)));
        assertThatThrownBy(() -> service.accept(accountId, PlatformType.YOUTUBE, PostType.VIDEO, request))
                .isInstanceOf(com.socialpublisher.cloud.api.ConflictException.class).hasMessageContaining("expired");
        verify(uploads, never()).save(any());
    }

    @Test
    void disabledPlatformIsUnavailableAndNothingIsSaved() {
        connectedYouTubeAccount(false);
        assertThatThrownBy(() -> service.accept(accountId, PlatformType.YOUTUBE, PostType.VIDEO, request))
                .isInstanceOf(PlatformUnavailableException.class);
        verify(uploads, never()).save(any());
    }

    @Test
    void platformThatIsNotRegisteredIsUnavailable() {
        when(accounts.findById(accountId)).thenReturn(Optional.of(account(PlatformType.YOUTUBE, null, true)));
        when(platforms.findByPlatform(PlatformType.YOUTUBE)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.accept(accountId, PlatformType.YOUTUBE, PostType.VIDEO, request))
                .isInstanceOf(PlatformUnavailableException.class);
    }

    @Test
    void bodyThatIsNotAJsonObjectIsRejected() {
        connectedYouTubeAccount(true);
        assertThatThrownBy(() -> service.accept(accountId, PlatformType.YOUTUBE, PostType.VIDEO,
                JSON.readTree("[1]"))).isInstanceOf(InvalidRequestException.class);
        verify(uploads, never()).save(any());
    }

    @Test
    void invalidRequestFromTheValidatorIsNotSaved() {
        connectedYouTubeAccount(true);
        org.mockito.Mockito.doThrow(new InvalidRequestException("'video_url' is required"))
                .when(validator).validate(PostType.VIDEO, request);
        assertThatThrownBy(() -> service.accept(accountId, PlatformType.YOUTUBE, PostType.VIDEO, request))
                .isInstanceOf(InvalidRequestException.class).hasMessageContaining("video_url");
        verify(uploads, never()).save(any());
    }

    @Test
    void acceptedRequestIsSavedAsAcceptedAndNothingIsSentToThePlatform() {
        connectedYouTubeAccount(true);
        when(uploads.save(any())).thenAnswer(call -> call.getArgument(0));

        Upload saved = service.accept(accountId, PlatformType.YOUTUBE, PostType.VIDEO, request);

        ArgumentCaptor<Upload> row = ArgumentCaptor.forClass(Upload.class);
        verify(uploads).save(row.capture());
        assertThat(row.getValue().status()).isEqualTo(UploadStatus.ACCEPTED);
        assertThat(row.getValue().accountId()).isEqualTo(accountId);
        assertThat(row.getValue().attempts()).isZero();
        assertThat(row.getValue().claimedUntil()).isNull();
        assertThat(row.getValue().request()).isEqualTo(request);
        assertThat(saved.id()).isNotNull();
        verify(validator).validate(PostType.VIDEO, request);
        verify(uploader, never()).step(any(), any());
    }

    @Test
    void getReturnsTheRowWithPostIdAndPermalinkFromThePlatformsTable() {
        UUID uploadId = UUID.randomUUID();
        Instant now = Instant.now();
        Upload row = new Upload(accountId, uploadId, PlatformType.YOUTUBE, PostType.VIDEO, request,
                UploadStatus.PUBLISHED, null, 1, now, null, now, now);
        when(uploads.find(accountId, uploadId)).thenReturn(Optional.of(row));
        when(uploader.result(row)).thenReturn(Optional.of(new UploadResult("vid1", "https://youtu.be/vid1")));

        UploadView view = service.get(accountId, uploadId);

        assertThat(view.upload()).isSameAs(row);
        assertThat(view.result().postId()).isEqualTo("vid1");
        assertThat(view.result().permalink()).isEqualTo("https://youtu.be/vid1");
    }

    @Test
    void getBeforeThePlatformReturnedAnythingHasNoResult() {
        UUID uploadId = UUID.randomUUID();
        Instant now = Instant.now();
        Upload row = new Upload(accountId, uploadId, PlatformType.YOUTUBE, PostType.VIDEO, request,
                UploadStatus.ACCEPTED, null, 0, now, null, now, now);
        when(uploads.find(accountId, uploadId)).thenReturn(Optional.of(row));
        when(uploader.result(row)).thenReturn(Optional.empty());
        assertThat(service.get(accountId, uploadId).result()).isNull();
    }

    @Test
    void getOfAnUploadUnderAnotherAccountIsNotFound() {
        UUID uploadId = UUID.randomUUID();
        when(uploads.find(accountId, uploadId)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.get(accountId, uploadId)).isInstanceOf(NotFoundException.class);
    }
}
