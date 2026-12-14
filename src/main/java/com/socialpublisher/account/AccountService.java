package com.socialpublisher.account;

import com.socialpublisher.config.AppProperties;
import com.socialpublisher.platform.Platform;
import com.socialpublisher.platform.PlatformAdapter;
import com.socialpublisher.platform.TokenSet;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

@Service
public class AccountService {
    private final java.util.Map<Platform, PlatformAdapter> adapters;
    private final AccountRepository accounts;
    private final JdbcClient jdbc;
    private final String redirectBase;
    private final SecureRandom random = new SecureRandom();

    public AccountService(List<PlatformAdapter> adapters, AccountRepository accounts, JdbcClient jdbc,
                          AppProperties properties) {
        this.adapters = adapters.stream().collect(Collectors.toMap(PlatformAdapter::platform, Function.identity()));
        this.accounts = accounts;
        this.jdbc = jdbc;
        this.redirectBase = properties.redirectBase().replaceAll("/+$", "");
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
        jdbc.sql("delete from oauth_state where expires_at < now()").update();
        jdbc.sql("insert into oauth_state (state, platform, expires_at) values (?, ?, now() + interval '10 minutes')")
                .params(state, platform.name()).update();
        return adapter.authorizationUrl(state, redirectUri(platform));
    }

    public Account finishLogin(Platform platform, String code, String state) {
        // Single use: the row is deleted as it is checked.
        int used = jdbc.sql("delete from oauth_state where state = ? and platform = ? and expires_at >= now()")
                .params(state, platform.name()).update();
        if (used != 1) throw new IllegalArgumentException("Login link expired or unknown, start again");
        PlatformAdapter adapter = adapter(platform);
        TokenSet tokens = adapter.exchangeCode(code, redirectUri(platform));
        return accounts.get(accounts.save(platform, adapter.profile(tokens), tokens));
    }

    /** For tokens generated in a platform's developer dashboard. */
    public Account connectWithToken(Platform platform, String accessToken) {
        TokenSet tokens = new TokenSet(accessToken, null, null);
        return accounts.get(accounts.save(platform, adapter(platform).profile(tokens), tokens));
    }

    /** Returns a usable token, refreshing and saving it when it is close to expiry. */
    public TokenSet freshTokens(UUID accountId) {
        Account account = accounts.get(accountId);
        TokenSet tokens = accounts.tokens(accountId);
        Duration margin = account.platform() == Platform.INSTAGRAM ? Duration.ofDays(7) : Duration.ofMinutes(5);
        if (tokens.expiresAt() == null || tokens.expiresAt().isAfter(Instant.now().plus(margin))) return tokens;
        TokenSet refreshed = adapter(account.platform()).refresh(tokens);
        accounts.save(account.platform(),
                new com.socialpublisher.platform.Profile(account.externalId(), account.displayName()), refreshed);
        return refreshed;
    }

    private String redirectUri(Platform platform) {
        return redirectBase + "/callback/" + platform.slug();
    }
}
