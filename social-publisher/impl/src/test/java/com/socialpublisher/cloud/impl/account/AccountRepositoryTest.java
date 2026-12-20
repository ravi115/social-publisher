package com.socialpublisher.cloud.impl.account;

import static org.assertj.core.api.Assertions.assertThat;

import com.socialpublisher.cloud.api.Account;
import com.socialpublisher.cloud.api.PlatformAccount;
import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.TokenSet;
import com.socialpublisher.cloud.impl.JpaTestApplication;
import com.socialpublisher.cloud.impl.platform.PlatformRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(classes = JpaTestApplication.class, webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {"spring.datasource.url=jdbc:h2:mem:accounts;DB_CLOSE_DELAY=-1",
                "spring.jpa.hibernate.ddl-auto=create-drop", "app.api-key=test-key",
                "app.encryption-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
                "app.oauth-redirect-base=https://test.invalid/social-publisher"})
class AccountRepositoryTest {
    @Autowired
    AccountRepository accounts;
    @Autowired
    PlatformRepository platforms;
    @Autowired
    JdbcTemplate jdbc;

    private UUID platformId;

    @BeforeEach
    void freshPlatform() {
        jdbc.update("delete from account");
        jdbc.update("delete from platform");
        platformId = platforms.insert(PlatformType.YOUTUBE, Map.of("client_id", "id")).id();
    }

    private static PlatformAccount person(String externalId, String name) {
        return new PlatformAccount(externalId, "user", name, null, List.of("scope.a", "scope.b"));
    }

    private static TokenSet tokens(String access, String refresh) {
        Instant now = Instant.now();
        return new TokenSet(access, refresh, now, now.plusSeconds(3600), List.of("scope.a"));
    }

    @Test
    void tokensAreEncryptedInTheTableAndReadBackInClearText() {
        Account saved = accounts.save(platformId, person("ext-1", "Ravi"), tokens("access-secret-123", "refresh-secret-456"));

        Map<String, Object> row = jdbc.queryForMap("select access_token, refresh_token from account");
        assertThat(row.get("ACCESS_TOKEN").toString()).isNotBlank().doesNotContain("access-secret-123");
        assertThat(row.get("REFRESH_TOKEN").toString()).isNotBlank().doesNotContain("refresh-secret-456");
        TokenSet read = accounts.tokens(saved.id()).orElseThrow();
        assertThat(read.accessToken()).isEqualTo("access-secret-123");
        assertThat(read.refreshToken()).isEqualTo("refresh-secret-456");
    }

    @Test
    void theSameAccountSignedInAgainUpdatesOneRow() {
        Account first = accounts.save(platformId, person("ext-1", "Old name"), tokens("a1", "r1"));
        Account second = accounts.save(platformId, person("ext-1", "New name"), tokens("a2", "r2"));

        assertThat(second.id()).isEqualTo(first.id());
        assertThat(jdbc.queryForObject("select count(*) from account", Integer.class)).isEqualTo(1);
        assertThat(second.displayName()).isEqualTo("New name");
        assertThat(accounts.tokens(first.id()).orElseThrow().accessToken()).isEqualTo("a2");
        assertThat(second.createdAt()).isEqualTo(first.createdAt());
    }

    @Test
    void anotherExternalAccountOnTheSamePlatformIsAnotherRow() {
        accounts.save(platformId, person("ext-1", "One"), tokens("a1", "r1"));
        accounts.save(platformId, person("ext-2", "Two"), tokens("a2", "r2"));
        assertThat(jdbc.queryForObject("select count(*) from account", Integer.class)).isEqualTo(2);
    }

    @Test
    void refreshTokenIsKeptWhenThePlatformSendsNoNewOne() {
        Account saved = accounts.save(platformId, person("ext-1", "Ravi"), tokens("a1", "keep-me"));
        accounts.save(platformId, person("ext-1", "Ravi"), tokens("a2", null));
        assertThat(accounts.tokens(saved.id()).orElseThrow().refreshToken()).isEqualTo("keep-me");
    }

    @Test
    void updatedTokensAreEncryptedAndReplaceTheOldOnes() {
        Account saved = accounts.save(platformId, person("ext-1", "Ravi"), tokens("a1", "r1"));
        accounts.updateTokens(saved.id(), tokens("renewed-access", null));

        String stored = jdbc.queryForObject("select access_token from account", String.class);
        assertThat(stored).doesNotContain("renewed-access");
        TokenSet read = accounts.tokens(saved.id()).orElseThrow();
        assertThat(read.accessToken()).isEqualTo("renewed-access");
        assertThat(read.refreshToken()).isEqualTo("r1");
    }

    @Test
    void accountReturnedToCallersCarriesNoTokenText() {
        Account saved = accounts.save(platformId, person("ext-1", "Ravi"), tokens("access-secret-123", "r1"));
        assertThat(saved.toString()).doesNotContain("access-secret-123");
        assertThat(saved.renewable()).isTrue();
    }
}
