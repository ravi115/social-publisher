package com.socialpublisher.cloud.impl.upload;

import com.socialpublisher.cloud.api.Account;
import com.socialpublisher.cloud.api.AccountStatus;
import com.socialpublisher.cloud.api.ConflictException;
import com.socialpublisher.cloud.api.InvalidRequestException;
import com.socialpublisher.cloud.api.NotFoundException;
import com.socialpublisher.cloud.api.PlatformRegistration;
import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.PlatformUnavailableException;
import com.socialpublisher.cloud.api.PostType;
import com.socialpublisher.cloud.api.upload.PlatformUploader;
import com.socialpublisher.cloud.api.upload.RequestValidator;
import com.socialpublisher.cloud.api.upload.Upload;
import com.socialpublisher.cloud.api.upload.UploadFilter;
import com.socialpublisher.cloud.api.upload.UploadPage;
import com.socialpublisher.cloud.api.upload.UploadResult;
import com.socialpublisher.cloud.api.upload.UploadService;
import com.socialpublisher.cloud.api.upload.UploadStatus;
import com.socialpublisher.cloud.api.upload.UploadView;
import com.socialpublisher.cloud.impl.account.AccountRepository;
import com.socialpublisher.cloud.impl.platform.PlatformRepository;
import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

@Service
public class UploadServiceImpl implements UploadService {
    private static final int MAX_PAGE_SIZE = 200;

    private final AccountRepository accounts;
    private final PlatformRepository platforms;
    private final UploadRepository uploads;
    private final Map<PlatformType, RequestValidator> validators = new EnumMap<>(PlatformType.class);
    private final Map<PlatformType, PlatformUploader> uploaders = new EnumMap<>(PlatformType.class);

    public UploadServiceImpl(AccountRepository accounts, PlatformRepository platforms, UploadRepository uploads,
                             List<RequestValidator> requestValidators, List<PlatformUploader> platformUploaders) {
        this.accounts = accounts;
        this.platforms = platforms;
        this.uploads = uploads;
        requestValidators.forEach(v -> validators.put(v.platform(), v));
        platformUploaders.forEach(u -> uploaders.put(u.platform(), u));
    }

    @Override
    public Upload accept(UUID accountId, PlatformType platform, PostType type, JsonNode request) {
        Account account = accounts.findById(accountId).orElseThrow(() -> new NotFoundException("Account not found"));
        if (account.platform() != platform) {
            throw new InvalidRequestException("This account is not a " + platform + " account");
        }
        if (account.status() != AccountStatus.CONNECTED) {
            throw new ConflictException("The sign-in of this account has expired. Reconnect it to publish");
        }
        PlatformRegistration registration = platforms.findByPlatform(platform)
                .orElseThrow(() -> new PlatformUnavailableException("This platform is not registered"));
        if (!registration.enabled()) {
            throw new PlatformUnavailableException(registration.statusMessage());
        }
        if (request == null || !request.isObject()) {
            throw new InvalidRequestException("The request body must be a JSON object");
        }
        RequestValidator validator = validators.get(platform);
        if (validator == null) {
            throw new InvalidRequestException("This platform cannot be uploaded to");
        }
        validator.validate(type, request);
        Instant now = Instant.now();
        return uploads.save(new Upload(accountId, UUID.randomUUID(), platform, type, request, UploadStatus.ACCEPTED,
                null, 0, now, null, now, now));
    }

    @Override
    public UploadView get(UUID accountId, UUID uploadId) {
        Upload upload = uploads.find(accountId, uploadId)
                .orElseThrow(() -> new NotFoundException("Upload not found"));
        return view(upload);
    }

    @Override
    public UploadPage list(UUID accountId, UploadFilter filter, int page, int size) {
        accounts.findById(accountId).orElseThrow(() -> new NotFoundException("Account not found"));
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        int safePage = Math.max(page, 0);
        UploadRepository.Page found = uploads.list(accountId, filter, safePage, safeSize);
        return new UploadPage(found.items().stream().map(this::view).toList(), safePage, safeSize, found.total());
    }

    private UploadView view(Upload upload) {
        PlatformUploader uploader = uploaders.get(upload.platform());
        UploadResult result = uploader == null ? null : uploader.result(upload).orElse(null);
        return new UploadView(upload, result);
    }
}
