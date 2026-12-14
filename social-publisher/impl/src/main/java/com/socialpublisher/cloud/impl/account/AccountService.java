package com.socialpublisher.cloud.impl.account;

import com.socialpublisher.cloud.impl.post.PostRepository;
import com.socialpublisher.cloud.api.Account;
import com.socialpublisher.cloud.api.AccountOperations;
import com.socialpublisher.cloud.api.Platform;
import com.socialpublisher.cloud.api.PlatformAdapter;
import com.socialpublisher.cloud.api.Profile;
import com.socialpublisher.cloud.api.TokenSet;
import com.socialpublisher.cloud.impl.config.AppProperties;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
public class AccountService implements AccountOperations {
    private static final Logger log = LoggerFactory.getLogger(AccountService.class);
    private final java.util.Map<Platform, PlatformAdapter> adapters;
    private final AccountRepository accounts;
    private final OAuthStateRepository states;
    private final PostRepository posts;
    private final String redirectBase;
    private final SecureRandom random = new SecureRandom();

    AccountService(List<PlatformAdapter> adapters, AccountRepository accounts, OAuthStateRepository states, PostRepository posts,
                          AppProperties properties) {
        this.adapters = adapters.stream().collect(Collectors.toMap(PlatformAdapter::platform, Function.identity()));
        this.accounts = accounts;
        this.states = states;
        this.posts = posts;
        this.redirectBase = properties.redirectBase().replaceAll("/+$", "");
        log.info("Redirect base {}; configured platforms: {}", redirectBase,
                adapters.stream().filter(PlatformAdapter::configured).map(PlatformAdapter::platform).toList());
    }

    @Override
    public List<Account> list() {
        return accounts.findAll();
    }

    @Override
    public void disconnect(UUID accountId) {
        log.info("Disconnecting account {}", accountId);
        posts.deleteByAccount(accountId);
        accounts.delete(accountId);
    }

    public PlatformAdapter adapter(Platform platform) {
        PlatformAdapter adapter = adapters.get(platform);
        if (adapter == null || !adapter.configured()) {
            throw new IllegalArgumentException(platform.slug() + " is not configured: set its client id and secret");
        }
        return adapter;
    }

    public String startLogin(Platform platform) {
        PlatformAdapter adapter = adapter(platform);
        byte[] bytes = new byte[24];
        random.nextBytes(bytes);
        String state = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        states.deleteExpired(Instant.now());
        states.save(new OAuthStateEntity(state, platform.name(), Instant.now().plus(Duration.ofMinutes(10))));
        log.info("Starting {} login", platform);
        return adapter.authorizationUrl(state, redirectUri(platform));
    }

    public Account finishLogin(Platform platform, String code, String state) {
        // Single use: the row is deleted as it is checked.
        int used = states.consume(state, platform.name(), Instant.now());
        if (used != 1) throw new IllegalArgumentException("Login link expired or unknown, start again");
        PlatformAdapter adapter = adapter(platform);
        log.info("Exchanging {} login code", platform);
        TokenSet tokens = adapter.exchangeCode(code, redirectUri(platform));
        Account account = accounts.get(accounts.save(platform, adapter.profile(tokens), tokens));
        log.info("Connected {} account {} (expires {})", platform, account.id(), account.expiresAt());
        return account;
    }

    /** For tokens generated in a platform's developer dashboard. */
    public Account connectWithToken(Platform platform, String accessToken) {
        PlatformAdapter adapter = adapter(platform);
        log.info("Connecting {} with a pasted token", platform);
        TokenSet tokens = adapter.adopt(accessToken);
        return accounts.get(accounts.save(platform, adapter.profile(tokens), tokens));
    }

    /** Instagram tokens die after 60 days unused, so renew them even when nothing is being published. */
    @Scheduled(initialDelay = 1, fixedDelay = 24 * 60, timeUnit = TimeUnit.MINUTES)
    void keepTokensAlive() {
        for (Account account : accounts.findAll()) {
            if (account.platform() != Platform.INSTAGRAM) continue;
            try {
                freshTokens(account.id());
            } catch (RuntimeException e) {
                log.error("Could not refresh account {}", account.id(), e);
            }
        }
    }

    /** Returns a usable token, refreshing and saving it when it is close to expiry. */
    public TokenSet freshTokens(UUID accountId) {
        Account account = accounts.get(accountId);
        TokenSet tokens = accounts.tokens(accountId);
        Duration margin = account.platform() == Platform.INSTAGRAM ? Duration.ofDays(30) : Duration.ofMinutes(5);
        if (tokens.expiresAt() == null || tokens.expiresAt().isAfter(Instant.now().plus(margin))) return tokens;
        log.info("Refreshing {} token for account {} (expires {})", account.platform(), accountId, tokens.expiresAt());
        TokenSet refreshed = adapter(account.platform()).refresh(tokens);
        accounts.save(account.platform(),
                new Profile(account.externalId(), account.displayName()), refreshed);
        return refreshed;
    }

    private String redirectUri(Platform platform) {
        return redirectBase + "/callback/" + platform.slug();
    }
}
