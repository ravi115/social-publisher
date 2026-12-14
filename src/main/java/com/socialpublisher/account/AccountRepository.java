package com.socialpublisher.account;

import com.socialpublisher.config.TokenCipher;
import com.socialpublisher.platform.Platform;
import com.socialpublisher.platform.Profile;
import com.socialpublisher.platform.TokenSet;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class AccountRepository {
    private final JdbcClient jdbc;
    private final TokenCipher cipher;

    public AccountRepository(JdbcClient jdbc, TokenCipher cipher) {
        this.jdbc = jdbc;
        this.cipher = cipher;
    }

    public UUID save(Platform platform, Profile profile, TokenSet tokens) {
        return jdbc.sql("""
                        insert into account (id, platform, external_id, display_name, access_token_enc, refresh_token_enc, expires_at)
                        values (?, ?, ?, ?, ?, ?, ?)
                        on conflict (platform, external_id) do update set display_name = excluded.display_name,
                            access_token_enc = excluded.access_token_enc,
                            refresh_token_enc = coalesce(excluded.refresh_token_enc, account.refresh_token_enc),
                            expires_at = excluded.expires_at, updated_at = now()
                        returning id""")
                .params(UUID.randomUUID(), platform.name(), profile.externalId(), profile.displayName(),
                        cipher.encrypt(tokens.accessToken()), cipher.encrypt(tokens.refreshToken()), timestamp(tokens.expiresAt()))
                .query(UUID.class).single();
    }

    public List<Account> findAll() {
        return jdbc.sql("select * from account order by platform, display_name").query((rs, row) -> map(rs)).list();
    }

    public Account get(UUID id) {
        Optional<Account> account = jdbc.sql("select * from account where id = ?").param(id)
                .query((rs, row) -> map(rs)).optional();
        return account.orElseThrow(() -> new NoSuchElementException("No account " + id));
    }

    public TokenSet tokens(UUID id) {
        return jdbc.sql("select access_token_enc, refresh_token_enc, expires_at from account where id = ?").param(id)
                .query((rs, row) -> new TokenSet(cipher.decrypt(rs.getString(1)), cipher.decrypt(rs.getString(2)),
                        instant(rs.getTimestamp(3))))
                .single();
    }

    public void delete(UUID id) {
        jdbc.sql("delete from account where id = ?").param(id).update();
    }

    private static Account map(ResultSet rs) throws SQLException {
        return new Account(rs.getObject("id", UUID.class), Platform.valueOf(rs.getString("platform")),
                rs.getString("external_id"), rs.getString("display_name"), instant(rs.getTimestamp("expires_at")));
    }

    private static Timestamp timestamp(Instant instant) {
        return instant == null ? null : Timestamp.from(instant);
    }

    private static Instant instant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }
}
