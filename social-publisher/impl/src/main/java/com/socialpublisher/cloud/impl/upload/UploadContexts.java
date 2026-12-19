package com.socialpublisher.cloud.impl.upload;

import com.socialpublisher.cloud.api.Account;
import com.socialpublisher.cloud.api.InvalidRequestException;
import com.socialpublisher.cloud.api.NotFoundException;
import com.socialpublisher.cloud.api.PlatformClient;
import com.socialpublisher.cloud.api.PlatformRegistration;
import com.socialpublisher.cloud.api.TokenSet;
import com.socialpublisher.cloud.api.upload.UploadContext;
import com.socialpublisher.cloud.impl.account.AccountRepository;
import com.socialpublisher.cloud.impl.client.PlatformClientFactory;
import com.socialpublisher.cloud.impl.platform.PlatformRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Loads what a step or a single post call needs, and renews an access token that is about to lapse. */
@Component
public class UploadContexts {
    private static final Duration RENEW_BEFORE = Duration.ofMinutes(2);

    private final AccountRepository accounts;
    private final PlatformRepository platforms;
    private final PlatformClientFactory clients;

    public UploadContexts(AccountRepository accounts, PlatformRepository platforms, PlatformClientFactory clients) {
        this.accounts = accounts;
        this.platforms = platforms;
        this.clients = clients;
    }

    public UploadContext load(UUID accountId) {
        Account account = accounts.findById(accountId).orElseThrow(() -> new NotFoundException("Account not found"));
        PlatformRegistration registration = platforms.findByPlatform(account.platform())
                .orElseThrow(() -> new NotFoundException("Platform is not registered"));
        TokenSet tokens = accounts.tokens(accountId).orElseThrow(() -> new NotFoundException("Account not found"));
        boolean lapsing = tokens.expiresAt() != null && tokens.expiresAt().isBefore(Instant.now().plus(RENEW_BEFORE));
        if (lapsing && tokens.refreshToken() != null) {
            PlatformClient client = clients.clientFor(registration);
            tokens = client.refresh(tokens);
            accounts.updateTokens(accountId, tokens);
        } else if (lapsing) {
            throw new InvalidRequestException("The sign-in of this account has expired. Reconnect it to publish");
        }
        return new UploadContext(account, registration, tokens);
    }
}
