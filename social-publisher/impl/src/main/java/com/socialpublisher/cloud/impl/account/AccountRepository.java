package com.socialpublisher.cloud.impl.account;

import com.socialpublisher.cloud.api.Account;
import com.socialpublisher.cloud.api.PlatformAccount;
import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.TokenSet;
import com.socialpublisher.cloud.impl.config.TokenCipher;
import com.socialpublisher.cloud.impl.platform.PlatformEntity;
import com.socialpublisher.cloud.impl.platform.PlatformJpaRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

/** Tokens are encrypted here and never leave the database layer in clear text except to a platform client. */
@Repository
public class AccountRepository {
    private final AccountJpaRepository jpa;
    private final PlatformJpaRepository platforms;
    private final TokenCipher cipher;

    public AccountRepository(AccountJpaRepository jpa, PlatformJpaRepository platforms, TokenCipher cipher) {
        this.jpa = jpa;
        this.platforms = platforms;
        this.cipher = cipher;
    }

    /** Inserts the account, or updates the row it already has. */
    public Account save(UUID platformId, PlatformAccount account, TokenSet tokens) {
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        AccountEntity e = jpa.findByPlatform_IdAndExternalId(platformId, account.externalId()).orElseGet(() -> {
            AccountEntity created = new AccountEntity();
            PlatformEntity platform = platforms.findById(platformId).orElseThrow();
            created.id = UUID.randomUUID();
            created.platform = platform;
            created.externalId = account.externalId();
            created.createdAt = now;
            return created;
        });
        e.username = account.username();
        e.displayName = account.displayName();
        e.pictureUrl = account.pictureUrl();
        e.scopes = String.join(" ", account.scopes());
        e.accessToken = cipher.encrypt(tokens.accessToken());
        // A platform may send the refresh token only the first time; keep the one we have.
        if (tokens.refreshToken() != null) {
            e.refreshToken = cipher.encrypt(tokens.refreshToken());
        }
        e.tokenIssuedAt = tokens.issuedAt().truncatedTo(ChronoUnit.MICROS);
        e.expiresAt = tokens.expiresAt() == null ? null : tokens.expiresAt().truncatedTo(ChronoUnit.MICROS);
        e.updatedAt = now;
        return toDomain(jpa.saveAndFlush(e));
    }

    public List<Account> findAll(PlatformType platform) {
        List<AccountEntity> rows = platform == null ? jpa.findAll() : jpa.findByPlatform_Platform(platform);
        return rows.stream().map(this::toDomain).sorted(Comparator.comparing(Account::createdAt)).toList();
    }

    public Optional<Account> findById(UUID id) {
        return jpa.findById(id).map(this::toDomain);
    }

    public boolean existsByPlatformId(UUID platformId) {
        return jpa.existsByPlatform_Id(platformId);
    }

    /** The decrypted tokens of an account. Only the upload worker and the post services call this. */
    public Optional<TokenSet> tokens(UUID id) {
        return jpa.findById(id).map(e -> new TokenSet(cipher.decrypt(e.accessToken),
                e.refreshToken == null ? null : cipher.decrypt(e.refreshToken), e.tokenIssuedAt, e.expiresAt,
                Arrays.stream(e.scopes.split(" ")).filter(x -> !x.isBlank()).toList()));
    }

    /** Stores a renewed access token; the refresh token is kept when the platform does not send a new one. */
    public void updateTokens(UUID id, TokenSet tokens) {
        AccountEntity e = jpa.findById(id).orElseThrow();
        e.accessToken = cipher.encrypt(tokens.accessToken());
        if (tokens.refreshToken() != null) {
            e.refreshToken = cipher.encrypt(tokens.refreshToken());
        }
        e.tokenIssuedAt = tokens.issuedAt().truncatedTo(ChronoUnit.MICROS);
        e.expiresAt = tokens.expiresAt() == null ? null : tokens.expiresAt().truncatedTo(ChronoUnit.MICROS);
        e.updatedAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
        jpa.saveAndFlush(e);
    }

    public void deleteById(UUID id) {
        jpa.deleteById(id);
    }

    private Account toDomain(AccountEntity e) {
        List<String> scopes = Arrays.stream(e.scopes.split(" ")).filter(s -> !s.isBlank()).toList();
        return new Account(e.id, e.platform.platformType(), e.externalId, e.username, e.displayName, e.pictureUrl,
                scopes, e.tokenIssuedAt, e.expiresAt, e.refreshToken != null, e.createdAt, e.updatedAt);
    }
}
