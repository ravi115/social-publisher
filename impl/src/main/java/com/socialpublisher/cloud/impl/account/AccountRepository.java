package com.socialpublisher.cloud.impl.account;

import com.socialpublisher.cloud.api.Account;
import com.socialpublisher.cloud.api.Platform;
import com.socialpublisher.cloud.api.Profile;
import com.socialpublisher.cloud.api.TokenSet;
import com.socialpublisher.cloud.impl.config.TokenCipher;
import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
public class AccountRepository {
    private final AccountJpaRepository jpa;
    private final TokenCipher cipher;

    AccountRepository(AccountJpaRepository jpa, TokenCipher cipher) {
        this.jpa = jpa;
        this.cipher = cipher;
    }

    /** Inserts or updates by platform and external id. An absent refresh token keeps the stored one. */
    public UUID save(Platform platform, Profile profile, TokenSet tokens) {
        AccountEntity entity = jpa.findByPlatformAndExternalId(platform.name(), profile.externalId())
                .orElseGet(() -> {
                    var created = new AccountEntity();
                    created.id = UUID.randomUUID();
                    created.platform = platform.name();
                    created.externalId = profile.externalId();
                    return created;
                });
        entity.displayName = profile.displayName();
        entity.accessTokenEnc = cipher.encrypt(tokens.accessToken());
        if (tokens.refreshToken() != null) entity.refreshTokenEnc = cipher.encrypt(tokens.refreshToken());
        entity.expiresAt = tokens.expiresAt();
        entity.updatedAt = Instant.now();
        return jpa.save(entity).id;
    }

    public List<Account> findAll() {
        return jpa.findAllByOrderByPlatformAscDisplayNameAsc().stream().map(AccountRepository::map).toList();
    }

    public Account get(UUID id) {
        return map(find(id));
    }

    public TokenSet tokens(UUID id) {
        AccountEntity entity = find(id);
        return new TokenSet(cipher.decrypt(entity.accessTokenEnc), cipher.decrypt(entity.refreshTokenEnc), entity.expiresAt);
    }

    public void delete(UUID id) {
        jpa.deleteById(id);
    }

    private AccountEntity find(UUID id) {
        return jpa.findById(id).orElseThrow(() -> new NoSuchElementException("No account " + id));
    }

    private static Account map(AccountEntity e) {
        return new Account(e.id, Platform.valueOf(e.platform), e.externalId, e.displayName, e.expiresAt);
    }
}
