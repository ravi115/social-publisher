package com.socialpublisher.cloud.impl.signin;

import com.socialpublisher.cloud.api.NotFoundException;
import com.socialpublisher.cloud.api.PlatformAccount;
import com.socialpublisher.cloud.api.PlatformCallException;
import com.socialpublisher.cloud.api.PlatformClient;
import com.socialpublisher.cloud.api.PlatformRegistration;
import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.PlatformUnavailableException;
import com.socialpublisher.cloud.api.SignInResult;
import com.socialpublisher.cloud.api.SignInService;
import com.socialpublisher.cloud.api.SignInStart;
import com.socialpublisher.cloud.api.TokenSet;
import com.socialpublisher.cloud.impl.account.AccountRepository;
import com.socialpublisher.cloud.impl.client.PlatformClientFactory;
import com.socialpublisher.cloud.impl.platform.PlatformJpaRepository;
import com.socialpublisher.cloud.impl.platform.PlatformRepository;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class SignInServiceImpl implements SignInService {
    private static final Logger log = LoggerFactory.getLogger(SignInServiceImpl.class);
    public static final Duration STATE_LIFETIME = Duration.ofMinutes(10);

    private final PlatformRepository platforms;
    private final PlatformJpaRepository platformRows;
    private final OAuthStateRepository states;
    private final AccountRepository accounts;
    private final PlatformClientFactory clients;
    private final SecureRandom random = new SecureRandom();

    public SignInServiceImpl(PlatformRepository platforms, PlatformJpaRepository platformRows,
                             OAuthStateRepository states, AccountRepository accounts, PlatformClientFactory clients) {
        this.platforms = platforms;
        this.platformRows = platformRows;
        this.states = states;
        this.accounts = accounts;
        this.clients = clients;
    }

    @Override
    public SignInStart start(PlatformType platform) {
        PlatformRegistration registration = registration(platform);
        if (!registration.enabled()) {
            throw new PlatformUnavailableException(registration.statusMessage());
        }
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String state = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        states.deleteExpired(Instant.now());
        states.save(new OAuthStateEntity(state, platformRows.getReferenceById(registration.id()),
                Instant.now().plus(STATE_LIFETIME)));
        log.info("Sign-in started for {}", platform);
        return new SignInStart(clients.clientFor(registration).authorizationUrl(state, registration.callbackUrl()), state);
    }

    @Override
    public SignInResult complete(PlatformType platform, String code, String state, String error, String cookieState) {
        SignInResult result = finish(platform, code, state, error, cookieState);
        log.info("Sign-in for {} ended: {}", platform, result);
        return result;
    }

    private SignInResult finish(PlatformType platform, String code, String state, String error, String cookieState) {
        if (state == null || !state.equals(cookieState)) {
            return SignInResult.EXPIRED;
        }
        OAuthStateEntity saved = states.findById(state).orElse(null);
        if (saved == null || states.deleteByState(state) != 1 || saved.expiresAt.isBefore(Instant.now())
                || saved.platform.platformType() != platform) {
            return SignInResult.EXPIRED;
        }
        if (error != null) {
            log.warn("{} returned the sign-in error {}", platform, error);
            return error.contains("cancel") || error.equals("access_denied")
                    ? SignInResult.CANCELLED : SignInResult.PLATFORM;
        }
        PlatformRegistration registration = registration(platform);
        if (!registration.enabled()) {
            return SignInResult.UNAVAILABLE;
        }
        if (code == null) {
            return SignInResult.PLATFORM;
        }
        try {
            PlatformClient client = clients.clientFor(registration);
            TokenSet tokens = client.exchangeCode(code, registration.callbackUrl());
            List<PlatformAccount> found = client.accounts(tokens);
            if (found.isEmpty()) {
                log.warn("{} returned no account for this sign-in", platform);
                return SignInResult.PLATFORM;
            }
            if (found.stream().anyMatch(a -> !a.scopes().containsAll(client.requiredPermissions()))) {
                log.warn("{} did not grant all of {}", platform, client.requiredPermissions());
                return SignInResult.PERMISSIONS;
            }
            found.forEach(account -> accounts.save(registration.id(), account, tokens));
            return SignInResult.CONNECTED;
        } catch (PlatformCallException e) {
            log.error("Sign-in with {} failed", platform, e);
            return SignInResult.PLATFORM;
        }
    }

    private PlatformRegistration registration(PlatformType platform) {
        return platforms.findByPlatform(platform)
                .orElseThrow(() -> new NotFoundException(platform + " is not registered"));
    }
}
